package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [AccountEntity::class],
    version = 1,
    exportSchema = false
)
abstract class RoutaDatabase : RoomDatabase() {
    abstract fun accountDao(): AccountDao

    companion object {
        private const val DB_NAME = "routa_vault.db"

        @Volatile
        private var INSTANCE: RoutaDatabase? = null

        fun getInstance(context: Context): RoutaDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    RoutaDatabase::class.java,
                    DB_NAME
                ).build().also { INSTANCE = it }
            }
        }
    }
}
