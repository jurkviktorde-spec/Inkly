package com.inkly.keyboard.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [SessionEntity::class, WordEntity::class], version = 1, exportSchema = true)
abstract class InklyDatabase : RoomDatabase() {
    abstract fun statsDao(): StatsDao

    companion object {
        fun create(context: Context): InklyDatabase =
            Room.databaseBuilder(context, InklyDatabase::class.java, "inkly.db").build()
    }
}
