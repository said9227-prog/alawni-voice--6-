package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [CommandAliasEntity::class, CommandHistoryEntity::class],
    version = 1,
    exportSchema = false
)
abstract class AlawniDatabase : RoomDatabase() {
    abstract fun commandAliasDao(): CommandAliasDao
    abstract fun commandHistoryDao(): CommandHistoryDao

    companion object {
        @Volatile
        private var instance: AlawniDatabase? = null

        fun getInstance(context: Context): AlawniDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AlawniDatabase::class.java,
                    "alawni_voice.db"
                ).build().also { instance = it }
            }
        }
    }
}
