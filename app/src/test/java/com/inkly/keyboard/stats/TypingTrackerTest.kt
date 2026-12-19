package com.inkly.keyboard.stats

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TypingTrackerTest {
    private var now = 1_000L
    private val tracker = TypingTracker(clock = { now })

    private fun type(text: String, stepMs: Long = 200) {
        for (c in text) {
            tracker.onText(c.toString())
            now += stepMs
        }
    }

    @Test
    fun countsCharsWordsAndActiveTime() {
        type("Привет мир привет ")
        val s = tracker.finish("ru")!!
        assertEquals(18, s.chars)
        assertEquals(3, s.words)
        assertEquals(mapOf("привет" to 2, "мир" to 1), s.wordCounts)
        assertEquals(17 * 200L, s.activeMs)
    }

    @Test
    fun longPausesAreNotActiveTime() {
        type("hi ")
        now += 60_000
        type("you")
        val s = tracker.finish("en")!!
        // 2 gaps inside "hi ", the 60s pause is skipped, 2 gaps inside "you"
        assertEquals(4 * 200L, s.activeMs)
        assertEquals(2, s.words)
    }

    @Test
    fun backspaceEditsCurrentWord() {
        type("helo")
        tracker.onBackspace()
        type("lo ")
        val s = tracker.finish("en")!!
        assertEquals(1, s.backspaces)
        assertEquals(mapOf("hello" to 1), s.wordCounts)
    }

    @Test
    fun ignoresSingleLettersAndNumbers() {
        type("a 42 I it's ")
        val s = tracker.finish("en")!!
        assertEquals(mapOf("it's" to 1), s.wordCounts)
    }

    @Test
    fun emptySessionIsNull() {
        assertNull(tracker.finish("en"))
    }

    @Test
    fun speedMath() {
        // 300 chars in one minute = 60 WPM, 300 CPM
        assertEquals(60.0, Speed.wpm(300, 60_000), 0.001)
        assertEquals(300.0, Speed.cpm(300, 60_000), 0.001)
        assertEquals(0.25, Speed.correctionRate(30, 10), 0.001)
    }
}
