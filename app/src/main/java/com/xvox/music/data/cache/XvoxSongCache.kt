package com.xvox.music.data.cache

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.xvox.music.core.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The library on disk, in front of MediaStore.
 *
 * Startup reads this first so the previous session's library is on screen before the provider is
 * ever queried; a completed scan then writes back through [write]. Every failure is swallowed on
 * purpose: a corrupt or missing database must degrade to "scan as usual", never to a crash.
 */
class XvoxSongCache(context: Context) {

    private val database = XvoxDatabase.get(context)
    private val dao = database.songDao()

    /** Cached songs, or an empty list on a first install / unreadable database. */
    suspend fun read(): List<Song> = withContext(Dispatchers.IO) {
        runCatching { dao.all().map { it.toSong() } }.getOrDefault(emptyList())
    }

    /** True when the cache has rows; cheaper than reading them all when only the fact matters. */
    suspend fun isEmpty(): Boolean = withContext(Dispatchers.IO) {
        runCatching { dao.count() == 0 }.getOrDefault(true)
    }

    /**
     * Persist one completed scan: upsert every returned song and drop rows the scan no longer sees
     * (deleted files, ejected volumes, revoked storage). One transaction, so a reader concurrent with
     * the write — a cold start racing a warm scan — never observes a half-written library.
     *
     * Never called with a failed scan: an empty list here means the device really has no music.
     */
    suspend fun write(songs: List<Song>) = withContext(Dispatchers.IO) {
        runCatching {
            val now = System.currentTimeMillis()
            val rows = songs.map { it.toEntity(now) }
            database.withTransaction {
                if (rows.isEmpty()) {
                    dao.clear()
                } else {
                    rows.chunked(CHUNK).forEach { dao.upsertAll(it) }
                    val keep = rows.asSequence().map { it.id }.toHashSet()
                    dao.ids().filterNot { it in keep }.chunked(CHUNK).forEach { dao.deleteIds(it) }
                }
            }
        }
    }

    /** Forget a single file immediately, e.g. after it was deleted from the app. */
    suspend fun remove(songId: Long) = withContext(Dispatchers.IO) {
        runCatching { dao.delete(songId) }
    }

    suspend fun clear() = withContext(Dispatchers.IO) {
        runCatching { dao.clear() }
    }

    private companion object {
        /** Well under SQLite's bind-variable ceiling, and a good write-batch size. */
        const val CHUNK = 500
    }
}

internal fun SongEntity.toSong(): Song = Song(
    id = id,
    title = title,
    artist = artist,
    contentUri = Uri.parse(contentUri),
    artworkUri = artworkUri?.takeIf { it.isNotBlank() }?.let(Uri::parse),
    duration = duration,
    sizeBytes = sizeBytes,
    folderName = folderName,
    folderPath = folderPath,
    source = source,
    displayName = displayName
)

internal fun Song.toEntity(indexedAt: Long): SongEntity = SongEntity(
    id = id,
    title = title,
    artist = artist,
    contentUri = contentUri.toString(),
    artworkUri = artworkUri?.toString(),
    duration = duration,
    sizeBytes = sizeBytes,
    folderName = folderName,
    folderPath = folderPath,
    source = source,
    displayName = displayName,
    indexedAt = indexedAt
)
