package com.xvox.music.data.cache

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert

/**
 * The only reader/writer of the persisted library.
 *
 * Everything here is a single statement: the batching, chunking and transaction live in
 * [XvoxSongCache], so Room only ever generates straight SQL. Reads and writes are suspend calls, so
 * the UI thread never touches SQLite.
 */
@Dao
interface SongDao {

    @Query("SELECT * FROM songs ORDER BY title COLLATE NOCASE ASC")
    suspend fun all(): List<SongEntity>

    @Query("SELECT COUNT(*) FROM songs")
    suspend fun count(): Int

    @Query("SELECT id FROM songs")
    suspend fun ids(): List<Long>

    @Query("SELECT * FROM songs WHERE id = :id LIMIT 1")
    suspend fun byId(id: Long): SongEntity?

    @Upsert
    suspend fun upsertAll(rows: List<SongEntity>)

    @Query("DELETE FROM songs WHERE id IN (:ids)")
    suspend fun deleteIds(ids: List<Long>)

    @Query("DELETE FROM songs WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM songs")
    suspend fun clear()
}
