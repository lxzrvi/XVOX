package com.xvox.music.data.cache

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * One row of the persisted device library.
 *
 * This is a flat copy of [com.xvox.music.core.model.Song]: URIs are stored as strings, everything
 * else is stored as the primitive the model already uses. Nothing is derived or dropped, so a cache
 * read reproduces exactly the songs the last successful MediaStore scan produced.
 */
@Entity(tableName = "songs")
data class SongEntity(
    @PrimaryKey val id: Long,
    val title: String,
    val artist: String,
    /** content:// URI Media3 plays. */
    val contentUri: String,
    /** content:// URI of the album cover, or null when the provider exposes none. */
    val artworkUri: String?,
    val duration: Long,
    val sizeBytes: Long,
    val folderName: String,
    val folderPath: String,
    val source: String,
    /** Real MediaStore filename, kept apart from the user-facing tag TITLE. */
    val displayName: String,
    /** When this row was last confirmed by a scan; lets a stale cache be reported instead of faked. */
    val indexedAt: Long = 0L
)
