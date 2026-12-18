package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.model.ForwardLog
import com.example.data.model.ForwardRule

@Database(
    entities = [ForwardRule::class, ForwardLog::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun forwardRuleDao(): ForwardRuleDao
    abstract fun forwardLogDao(): ForwardLogDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "relaysms.db"
                ).build().also { instance = it }
            }
        }
    }
}
