package com.inkly.keyboard.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface StatsDao {
    @Insert
    suspend fun insertSession(session: SessionEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertWordIfAbsent(word: WordEntity): Long

    // Two statements instead of UPSERT: SQLite on API 26-29 does not support ON CONFLICT DO UPDATE.
    @Query("UPDATE words SET count = count + :count, lastUsedAt = :usedAt WHERE word = :word")
    suspend fun incrementWord(word: String, count: Long, usedAt: Long)

    @Transaction
    suspend fun addSession(session: SessionEntity, wordCounts: Map<String, Int>) {
        insertSession(session)
        for ((word, count) in wordCounts) {
            insertWordIfAbsent(WordEntity(word, 0, session.endedAt))
            incrementWord(word, count.toLong(), session.endedAt)
        }
    }

    @Query(
        """
        SELECT COUNT(*) AS sessions,
               COALESCE(SUM(chars), 0) AS chars,
               COALESCE(SUM(words), 0) AS words,
               COALESCE(SUM(backspaces), 0) AS backspaces,
               COALESCE(SUM(activeMs), 0) AS activeMs
        FROM sessions WHERE startedAt >= :since
        """
    )
    fun totals(since: Long): Flow<Totals>

    /** Best session speed; tiny sessions are ignored so one quick "ok" is not a record. */
    @Query(
        """
        SELECT MAX(chars * 12000.0 / activeMs) FROM sessions
        WHERE startedAt >= :since AND activeMs >= 10000 AND chars >= 50
        """
    )
    fun bestWpm(since: Long): Flow<Double?>

    @Query("SELECT * FROM sessions WHERE startedAt >= :since ORDER BY startedAt")
    fun sessionsSince(since: Long): Flow<List<SessionEntity>>

    @Query("SELECT * FROM words ORDER BY count DESC, lastUsedAt DESC LIMIT :limit")
    fun topWords(limit: Int): Flow<List<WordEntity>>

    @Query("DELETE FROM sessions")
    suspend fun deleteSessions()

    @Query("DELETE FROM words")
    suspend fun deleteWords()

    @Transaction
    suspend fun deleteAll() {
        deleteSessions()
        deleteWords()
    }
}
