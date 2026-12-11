package com.metrolist.android.spotifyimport

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Base64
import androidx.core.net.toUri
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.spotifyimport.SpotifyImportManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import meow.nyx.spotlib.PlaylistMeta
import meow.nyx.spotlib.PlaylistSource
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import timber.log.Timber
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Official Spotify account integration via Authorization Code with PKCE.
 * Only playlist metadata is read; audio playback stays on Audici sources.
 * Tokens live in secure settings on the device, no password is stored.
 */
object SpotifyOAuth {
    const val REDIRECT_URI = "audici://spotify-callback"
    const val LIKED_URI = "audici:spotify:liked-songs"
    private const val AUTHORIZE_URL = "https://accounts.spotify.com/authorize"
    private const val TOKEN_URL = "https://accounts.spotify.com/api/token"
    private const val API_BASE = "https://api.spotify.com/v1"
    private const val SCOPES = "playlist-read-private playlist-read-collaborative user-library-read"
    private const val MAX_TRACKS = 5_000

    private val http = OkHttpClient()
    private val json = Json { ignoreUnknownKeys = true }

    /** Bumped after a successful sign-in so open screens can load the library. */
    private val _authCompletedAt = MutableStateFlow(0L)
    val authCompletedAt: StateFlow<Long> = _authCompletedAt

    val isConnected: Boolean
        get() = Settings.shared.spotifyOAuthToken.isNotBlank()

    fun beginAuth(context: Context) {
        val clientId = Settings.shared.spotifyClientId.trim()
        require(clientId.isNotBlank()) { "Spotify Client ID is empty" }
        val verifier = randomUrlSafe(64)
        val state = randomUrlSafe(24)
        Settings.shared.spotifyOAuthPending = "$verifier|$state"
        val challenge =
            Base64.encodeToString(
                MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII)),
                Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP,
            )
        val url =
            AUTHORIZE_URL.toUri()
                .buildUpon()
                .appendQueryParameter("client_id", clientId)
                .appendQueryParameter("response_type", "code")
                .appendQueryParameter("redirect_uri", REDIRECT_URI)
                .appendQueryParameter("scope", SCOPES)
                .appendQueryParameter("code_challenge_method", "S256")
                .appendQueryParameter("code_challenge", challenge)
                .appendQueryParameter("state", state)
                .build()
        context.startActivity(Intent(Intent.ACTION_VIEW, url))
    }

    /** Returns true when [uri] was the Spotify callback (handled or rejected). */
    suspend fun handleCallback(uri: Uri?): Boolean {
        if (uri == null || uri.scheme != "audici" || uri.host != "spotify-callback") return false
        val pending = Settings.shared.spotifyOAuthPending
        Settings.shared.spotifyOAuthPending = ""
        val (verifier, expectedState) = pending.split("|", limit = 2).let {
            (it.getOrNull(0).orEmpty()) to (it.getOrNull(1).orEmpty())
        }
        val code = uri.getQueryParameter("code").orEmpty()
        val state = uri.getQueryParameter("state").orEmpty()
        if (code.isBlank() || verifier.isBlank() || state != expectedState) {
            Timber.tag("SpotifyOAuth").w("Spotify callback rejected: missing code or state mismatch")
            return true
        }
        try {
            val tokens =
                tokenRequest(
                    FormBody.Builder()
                        .add("grant_type", "authorization_code")
                        .add("code", code)
                        .add("redirect_uri", REDIRECT_URI)
                        .add("client_id", Settings.shared.spotifyClientId.trim())
                        .add("code_verifier", verifier)
                        .build(),
                )
            storeTokens(tokens)
            _authCompletedAt.value = System.currentTimeMillis()
            Timber.tag("SpotifyOAuth").i("Spotify OAuth sign-in completed")
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Timber.tag("SpotifyOAuth").e(error, "Spotify OAuth code exchange failed")
        }
        return true
    }

    fun disconnect() {
        Settings.shared.spotifyOAuthToken = ""
        Settings.shared.spotifyOAuthPending = ""
    }

    suspend fun loadPlaylists(likedSongsName: String): List<PlaylistMeta> {
        val playlists = mutableListOf<PlaylistMeta>()
        val likedTotal =
            runCatching {
                apiGet("$API_BASE/me/tracks?limit=1")["total"]?.jsonPrimitive?.intOrNull ?: 0
            }.getOrDefault(0)
        playlists +=
            PlaylistMeta(
                uri = LIKED_URI,
                name = likedSongsName,
                source = PlaylistSource.LIKED_SONGS,
                trackCount = likedTotal,
            )
        var next: String? = "$API_BASE/me/playlists?limit=50"
        while (next != null) {
            val page = apiGet(next)
            page["items"]?.jsonArray.orEmpty().forEach { item ->
                val obj = item.jsonObject
                val id = obj["id"]?.jsonPrimitive?.contentOrNull ?: return@forEach
                playlists +=
                    PlaylistMeta(
                        uri = "spotify:playlist:$id",
                        name = obj["name"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                        owner = obj["owner"]?.jsonObject?.get("display_name")?.jsonPrimitive?.contentOrNull,
                        description = obj["description"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                        image = firstImageUrl(obj["images"]),
                        trackCount = obj["tracks"]?.jsonObject?.get("total")?.jsonPrimitive?.intOrNull ?: 0,
                    )
            }
            next = page["next"]?.jsonPrimitive?.contentOrNull
        }
        return playlists
    }

    suspend fun loadPlaylistsForImport(
        playlists: List<PlaylistMeta>,
        onTrackProgress: ((playlistIndex: Int, totalPlaylists: Int, loaded: Int, total: Int) -> Unit)? = null,
    ): SpotifyImportManager.LoadedPlaylists {
        val loaded = mutableListOf<SpotifyImportManager.LoadedPlaylist>()
        val failures = mutableListOf<SpotifyImportManager.PlaylistFailure>()
        playlists.forEachIndexed { index, playlist ->
            try {
                val tracks = loadTracks(playlist) { count ->
                    onTrackProgress?.invoke(index + 1, playlists.size, count, playlist.trackCount)
                }
                check(tracks.isNotEmpty()) { "The Spotify playlist has no importable tracks" }
                loaded +=
                    SpotifyImportManager.LoadedPlaylist(
                        uri = playlist.uri,
                        name = playlist.name,
                        image = playlist.image,
                        tracks = tracks.take(MAX_TRACKS),
                        reachedTrackLimit = tracks.size > MAX_TRACKS,
                    )
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                failures += SpotifyImportManager.PlaylistFailure(playlist.name, error.message.orEmpty())
            }
        }
        check(loaded.isNotEmpty()) { "The selected Spotify playlists have no importable tracks" }
        return SpotifyImportManager.LoadedPlaylists(loaded, failures.size, failures)
    }

    private suspend fun loadTracks(
        playlist: PlaylistMeta,
        onProgress: (Int) -> Unit,
    ): List<SpotifyImportManager.ImportTrack> {
        val tracks = mutableListOf<SpotifyImportManager.ImportTrack>()
        var next: String? =
            if (playlist.source == PlaylistSource.LIKED_SONGS || playlist.uri == LIKED_URI) {
                "$API_BASE/me/tracks?limit=50"
            } else {
                val id = playlist.uri.substringAfterLast(':')
                "$API_BASE/playlists/$id/tracks?limit=100"
            }
        while (next != null && tracks.size <= MAX_TRACKS) {
            val page = apiGet(next)
            page["items"]?.jsonArray.orEmpty().forEach { item ->
                val track = item.jsonObject["track"]?.jsonObject ?: return@forEach
                if (track["is_local"]?.jsonPrimitive?.contentOrNull == "true") return@forEach
                if (track["type"]?.jsonPrimitive?.contentOrNull != "track") return@forEach
                val title = track["name"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                if (title.isBlank()) return@forEach
                val artists =
                    track["artists"]?.jsonArray.orEmpty()
                        .mapNotNull { it.jsonObject["name"]?.jsonPrimitive?.contentOrNull }
                        .joinToString(", ")
                tracks +=
                    SpotifyImportManager.ImportTrack(
                        title = title,
                        artist = artists,
                        album = track["album"]?.jsonObject?.get("name")?.jsonPrimitive?.contentOrNull.orEmpty(),
                        durationSeconds = track["duration_ms"]?.jsonPrimitive?.longOrNull?.div(1000),
                    )
            }
            onProgress(tracks.size)
            next = page["next"]?.jsonPrimitive?.contentOrNull
        }
        return tracks
    }

    private fun firstImageUrl(images: kotlinx.serialization.json.JsonElement?): String? =
        (images as? JsonArray)?.firstOrNull()?.jsonObject?.get("url")?.jsonPrimitive?.contentOrNull

    private suspend fun apiGet(url: String): JsonObject =
        withContext(Dispatchers.IO) {
            val request =
                Request.Builder()
                    .url(url)
                    .header("Authorization", "Bearer ${accessToken()}")
                    .build()
            http.newCall(request).execute().use { response ->
                val body = response.body.string()
                check(response.isSuccessful) { "Spotify API error ${response.code}" }
                json.parseToJsonElement(body).jsonObject
            }
        }

    private suspend fun accessToken(): String {
        val stored = Settings.shared.spotifyOAuthToken.split("|")
        val access = stored.getOrNull(0).orEmpty()
        val refresh = stored.getOrNull(1).orEmpty()
        val expiresAt = stored.getOrNull(2)?.toLongOrNull() ?: 0L
        if (access.isNotBlank() && System.currentTimeMillis() < expiresAt - 60_000) return access
        check(refresh.isNotBlank()) { "Sign in to Spotify first" }
        val tokens =
            tokenRequest(
                FormBody.Builder()
                    .add("grant_type", "refresh_token")
                    .add("refresh_token", refresh)
                    .add("client_id", Settings.shared.spotifyClientId.trim())
                    .build(),
                fallbackRefresh = refresh,
            )
        storeTokens(tokens)
        return tokens.first
    }

    /** Returns access token, refresh token, expiry epoch millis. */
    private suspend fun tokenRequest(
        form: FormBody,
        fallbackRefresh: String = "",
    ): Triple<String, String, Long> =
        withContext(Dispatchers.IO) {
            val request = Request.Builder().url(TOKEN_URL).post(form).build()
            http.newCall(request).execute().use { response ->
                val body = response.body.string()
                check(response.isSuccessful) { "Spotify token error ${response.code}" }
                val obj = json.parseToJsonElement(body).jsonObject
                val access = obj["access_token"]?.jsonPrimitive?.contentOrNull.orEmpty()
                check(access.isNotBlank()) { "Spotify token response has no access token" }
                val refresh = obj["refresh_token"]?.jsonPrimitive?.contentOrNull ?: fallbackRefresh
                val expiresIn = obj["expires_in"]?.jsonPrimitive?.longOrNull ?: 3600L
                Triple(access, refresh, System.currentTimeMillis() + expiresIn * 1000)
            }
        }

    private fun storeTokens(tokens: Triple<String, String, Long>) {
        Settings.shared.spotifyOAuthToken = "${tokens.first}|${tokens.second}|${tokens.third}"
    }

    private fun randomUrlSafe(bytes: Int): String {
        val buffer = ByteArray(bytes)
        SecureRandom().nextBytes(buffer)
        return Base64.encodeToString(buffer, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
    }
}
