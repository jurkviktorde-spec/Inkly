package com.inkly.keyboard.data

import com.inkly.keyboard.stats.SessionSnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

class StatsRepository(
    private val dao: StatsDao,
    private val appScope: CoroutineScope,
) {
    /** Fire-and-forget: called from the keyboard when a text field loses focus. */
    fun save(snapshot: SessionSnapshot) {
        appScope.launch {
            dao.addSession(
                SessionEntity(
                    startedAt = snapshot.startedAt,
                    endedAt = snapshot.endedAt,
                    activeMs = snapshot.activeMs,
                    chars = snapshot.chars,
                    words = snapshot.words,
                    backspaces = snapshot.backspaces,
                    language = snapshot.language,
                ),
                snapshot.wordCounts,
            )
        }
    }

    fun totals(since: Long): Flow<Totals> = dao.totals(since)
    fun bestWpm(since: Long): Flow<Double?> = dao.bestWpm(since)
    fun sessionsSince(since: Long): Flow<List<SessionEntity>> = dao.sessionsSince(since)
    fun topWords(limit: Int): Flow<List<WordEntity>> = dao.topWords(limit)
    suspend fun deleteAll() = dao.deleteAll()
}
