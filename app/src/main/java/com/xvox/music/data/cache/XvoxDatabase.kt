package com.xvox.music.data.cache

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * The persisted device library.
 *
 * One process-wide instance: opening a second Room database for the same file would double the
 * connection pool for no reason, and playback/service code also reads the cover URIs.
 */
@Database(entities = [SongEntity::class], version = 1, exportSchema = false)
abstract class XvoxDatabase : RoomDatabase() {

    abstract fun songDao(): SongDao

    companion object {
        private const val NAME = "xvox-library.db"

        @Volatile
        private var instance: XvoxDatabase? = null

        fun get(context: Context): XvoxDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    XvoxDatabase::class.java,
                    NAME
                )
                    .build()
                    .also { instance = it }
            }
    }
}
