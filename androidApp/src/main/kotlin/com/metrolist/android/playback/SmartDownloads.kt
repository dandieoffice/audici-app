/*
 * Audici Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.playback

import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.KIND_DOWNLOAD
import com.metrolist.shared.db.entities.toSongItem
import com.metrolist.shared.db.historySongStatistics
import com.metrolist.shared.db.isPlayable
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.youtube.playback.PlaybackNetworkStateStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import timber.log.Timber

/**
 * Unduhan pintar: lagu yang sering diputar otomatis tersimpan buat offline,
 * yang jarang diputar bersih sendiri.
 *
 * Hanya lagu yang dicatat di sini yang boleh dibuang otomatis. Unduhan
 * manual user tidak pernah disentuh: lagu unduhan yang tidak ada di catatan
 * ini dianggap manual. Kalau user menghapus unduhan pintar sendiri, lagu itu
 * masuk daftar pengecualian supaya tidak diunduh ulang diam-diam.
 */
object SmartDownloads {
    private const val DAY_MS = 86_400_000L
    private const val WINDOW_MS = 30 * DAY_MS
    private const val MIN_PLAYS = 3
    private const val SYNC_INTERVAL_MS = 12 * 60 * 60 * 1000L
    private const val EXCLUSION_MS = 90 * DAY_MS
    private const val NEW_ENTRY_GRACE_MS = 7 * DAY_MS
    private const val MISSING_ENTRY_MS = DAY_MS
    private const val MAX_SMART_SONGS = 100
    private const val MAX_ADDITIONS_PER_SYNC = 20

    private val json = Json { ignoreUnknownKeys = true }
    private val lock = Any()

    @Serializable
    private data class Entry(
        val songId: String,
        val at: Long,
    )

    @Serializable
    private data class Registry(
        val smart: List<Entry> = emptyList(),
        val excluded: List<Entry> = emptyList(),
    )

    private fun read(): Registry {
        val raw = Settings.shared.smartDownloadsJson
        if (raw.isBlank()) return Registry()
        return runCatching { json.decodeFromString<Registry>(raw) }.getOrDefault(Registry())
    }

    private fun write(registry: Registry) {
        Settings.shared.smartDownloadsJson =
            if (registry.smart.isEmpty() && registry.excluded.isEmpty()) "" else json.encodeToString(registry)
    }

    internal fun smartIds(): Set<String> = synchronized(lock) { read().smart.mapTo(mutableSetOf()) { it.songId } }

    private fun remember(songId: String) =
        synchronized(lock) {
            val registry = read()
            if (registry.smart.none { it.songId == songId }) {
                write(registry.copy(smart = registry.smart + Entry(songId, System.currentTimeMillis())))
            }
        }

    /** Lagu dibuang dari catatan pintar. [exclude] true kalau user sendiri yang menghapus. */
    internal fun forget(
        songId: String,
        exclude: Boolean,
    ) = synchronized(lock) {
        val registry = read()
        val now = System.currentTimeMillis()
        val excluded =
            if (exclude && registry.smart.any { it.songId == songId }) {
                registry.excluded.filterNot { it.songId == songId } + Entry(songId, now)
            } else {
                registry.excluded
            }
        write(registry.copy(smart = registry.smart.filterNot { it.songId == songId }, excluded = excluded))
    }

    /** Semua unduhan dibersihkan user: catatan pintar ikut kosong dan tidak diisi ulang diam-diam. */
    internal fun forgetAll() =
        synchronized(lock) {
            val registry = read()
            val now = System.currentTimeMillis()
            val excluded =
                (registry.excluded + registry.smart.map { Entry(it.songId, now) })
                    .groupBy { it.songId }
                    .map { (_, entries) -> entries.maxBy { it.at } }
            write(Registry(excluded = excluded))
        }

    suspend fun sync(
        database: MusicDatabase,
        downloadManager: SongDownloadManager,
        audioCacheManager: AudioCacheManager,
        force: Boolean = false,
    ) = withContext(Dispatchers.IO) {
        val settings = Settings.shared
        if (!settings.smartDownloadsEnabled) return@withContext
        val now = System.currentTimeMillis()
        if (!force && now - settings.smartDownloadsLastSync < SYNC_INTERVAL_MS) return@withContext

        val stats = database.historySongStatistics(now - WINDOW_MS, now)
        val statById = stats.associateBy { it.songId }
        val downloaded =
            database
                .dao()
                .cachedAudioByKind(KIND_DOWNLOAD)
                .first()
                .associateBy { it.songId }
        val registry = synchronized(lock) { read() }
        val smartEntries = registry.smart.associateBy { it.songId }
        val excludedIds =
            registry.excluded
                .filter { now - it.at < EXCLUSION_MS }
                .mapTo(mutableSetOf()) { it.songId }

        // Catatan yang berkasnya sudah tidak ada (unduhan gagal atau dibuang
        // lewat jalur lain) dilepas supaya lagunya bisa dicoba lagi nanti.
        val missing =
            smartEntries.values.filter { entry ->
                entry.songId !in downloaded && now - entry.at > MISSING_ENTRY_MS
            }
        missing.forEach { forget(it.songId, exclude = false) }

        // Bersih sendiri: unduhan pintar yang tidak diputar dalam jendela
        // riwayat dibuang. Unduhan manual tidak ada di catatan, jadi aman.
        val stale =
            smartEntries.values.filter { entry ->
                entry.songId in downloaded &&
                    entry.songId !in statById &&
                    now - entry.at > NEW_ENTRY_GRACE_MS
            }
        stale.forEach { entry -> removeSmart(database, downloadManager, audioCacheManager, entry.songId) }

        // Batas ukuran: buang yang paling lama tidak diputar sampai di bawah batas.
        val limitBytes = settings.smartDownloadsLimitMb.coerceAtLeast(128) * 1024L * 1024L
        val remainingSmart =
            smartEntries.keys
                .filter { it in downloaded && stale.none { entry -> entry.songId == it } }
                .sortedBy { statById[it]?.lastPlayedAt ?: 0L }
        var smartSize = remainingSmart.sumOf { downloaded[it]?.fileSize ?: 0L }
        val keptSmart = remainingSmart.toMutableSet()
        for (songId in remainingSmart) {
            if (smartSize <= limitBytes) break
            smartSize -= downloaded[songId]?.fileSize ?: 0L
            keptSmart.remove(songId)
            removeSmart(database, downloadManager, audioCacheManager, songId)
        }

        // Tambah lagu yang sering diputar. Hanya saat ada jaringan dan bukan
        // data seluler, supaya kuota user tidak terkuras diam-diam.
        val network = PlaybackNetworkStateStore.current
        if (network.connected && !network.isCellular && smartSize < limitBytes) {
            val currentSmartIds = smartIds()
            val candidates =
                stats
                    .filter { it.isPlayable && it.playCount >= MIN_PLAYS }
                    .filter { it.songId !in downloaded && it.songId !in currentSmartIds && it.songId !in excludedIds }
                    .sortedWith(compareByDescending({ it.playCount }).thenByDescending { it.lastPlayedAt })
            var additions = 0
            for (candidate in candidates) {
                if (additions >= MAX_ADDITIONS_PER_SYNC) break
                if (keptSmart.size + additions >= MAX_SMART_SONGS) break
                if (smartSize >= limitBytes) break
                val song = database.dao().getSongById(candidate.songId)?.toSongItem() ?: continue
                if (song.isLocal || song.isUploaded) continue
                remember(song.id)
                if (downloadManager.download(song)) {
                    additions++
                } else {
                    forget(song.id, exclude = false)
                }
            }
            if (additions > 0) Timber.i("Smart downloads queued %d songs", additions)
        }

        settings.smartDownloadsLastSync = now
    }

    private suspend fun removeSmart(
        database: MusicDatabase,
        downloadManager: SongDownloadManager,
        audioCacheManager: AudioCacheManager,
        songId: String,
    ) {
        val song = database.dao().getSongById(songId)?.toSongItem()
        val removed =
            if (song != null) {
                downloadManager.removeDownload(song, smartCleanup = true)
            } else {
                audioCacheManager.removeDownload(songId)
            }
        if (removed) forget(songId, exclude = false)
    }
}
