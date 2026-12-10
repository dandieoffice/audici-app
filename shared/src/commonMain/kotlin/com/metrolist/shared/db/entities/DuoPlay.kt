/**
 * Audici Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.db.entities

import androidx.room3.Entity
import androidx.room3.Index
import androidx.room3.PrimaryKey

/**
 * One Duo track that was actually listened to together in an AuDuo room.
 * Snapshot-style columns on purpose: a Duo track can be a remote-only track
 * without a catalog song row, so there is no foreign key to [SongEntity].
 * The local history `event` table cannot tell Duo plays apart from solo
 * plays, which is why Duo gets its own table.
 */
@Entity(
    tableName = "duo_play",
    indices = [
        Index(value = ["playedAtMs"]),
    ],
)
data class DuoPlay(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val songId: String,
    val title: String,
    val artists: String,
    val album: String? = null,
    val thumbnailUrl: String? = null,
    val durationMs: Long? = null,
    val playTimeMs: Long,
    val playedAtMs: Long,
    val roomCode: String,
    /** Partner usernames in the room, joined with ", ", excluding the local user. */
    val partners: String,
)
