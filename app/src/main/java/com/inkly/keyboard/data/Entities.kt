package com.inkly.keyboard.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "sessions", indices = [Index("startedAt")])
data class SessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startedAt: Long,
    val endedAt: Long,
    val activeMs: Long,
    val chars: Int,
    val words: Int,
    val backspaces: Int,
    val language: String,
)

@Entity(tableName = "words")
data class WordEntity(
    @PrimaryKey val word: String,
    val count: Long,
    val lastUsedAt: Long,
)

data class Totals(
    @ColumnInfo(name = "sessions") val sessions: Int,
    @ColumnInfo(name = "chars") val chars: Long,
    @ColumnInfo(name = "words") val words: Long,
    @ColumnInfo(name = "backspaces") val backspaces: Long,
    @ColumnInfo(name = "activeMs") val activeMs: Long,
)
