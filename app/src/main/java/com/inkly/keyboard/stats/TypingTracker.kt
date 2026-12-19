package com.inkly.keyboard.stats

/**
 * Collects statistics for one typing session (one text field focus).
 *
 * Pure Kotlin with an injectable clock so it can be unit tested on the JVM.
 * Active time only counts gaps between keystrokes that are shorter than
 * [idleThresholdMs], so pauses to think or read do not lower the speed.
 */
class TypingTracker(
    private val clock: () -> Long = System::currentTimeMillis,
    private val idleThresholdMs: Long = DEFAULT_IDLE_THRESHOLD_MS,
) {
    private var startedAt = 0L
    private var lastKeyAt = 0L
    private var activeMs = 0L
    private var chars = 0
    private var words = 0
    private var backspaces = 0
    private val wordCounts = HashMap<String, Int>()
    private val currentWord = StringBuilder()

    val isEmpty: Boolean get() = chars == 0 && backspaces == 0

    /** Text committed by the keyboard: a letter, a space, punctuation or a newline. */
    fun onText(text: String) {
        keystroke()
        for (c in text) {
            chars++
            if (c.isLetterOrDigit() || (c in WORD_JOINERS && currentWord.isNotEmpty())) {
                currentWord.append(c)
            } else {
                flushWord()
            }
        }
    }

    fun onBackspace() {
        keystroke()
        backspaces++
        if (currentWord.isNotEmpty()) currentWord.setLength(currentWord.length - 1)
    }

    /** The cursor moved somewhere else: the word being typed can no longer be trusted. */
    fun breakWord() {
        currentWord.setLength(0)
    }

    /** Finishes the session and returns its data, or null when nothing was typed. */
    fun finish(language: String): SessionSnapshot? {
        flushWord()
        if (isEmpty) {
            reset()
            return null
        }
        val snapshot = SessionSnapshot(
            startedAt = startedAt,
            endedAt = lastKeyAt,
            activeMs = activeMs,
            chars = chars,
            words = words,
            backspaces = backspaces,
            language = language,
            wordCounts = wordCounts.toMap(),
        )
        reset()
        return snapshot
    }

    fun reset() {
        startedAt = 0L
        lastKeyAt = 0L
        activeMs = 0L
        chars = 0
        words = 0
        backspaces = 0
        wordCounts.clear()
        currentWord.setLength(0)
    }

    private fun keystroke() {
        val now = clock()
        if (startedAt == 0L) startedAt = now
        if (lastKeyAt != 0L) {
            val gap = now - lastKeyAt
            if (gap in 0..idleThresholdMs) activeMs += gap
        }
        lastKeyAt = now
    }

    private fun flushWord() {
        // Trim trailing joiners like "it's-" -> "it's"
        while (currentWord.isNotEmpty() && currentWord.last() in WORD_JOINERS) {
            currentWord.setLength(currentWord.length - 1)
        }
        val word = currentWord.toString().lowercase()
        currentWord.setLength(0)
        if (word.length < MIN_WORD_LENGTH || word.length > MAX_WORD_LENGTH) return
        if (word.none { it.isLetter() }) return
        words++
        wordCounts[word] = (wordCounts[word] ?: 0) + 1
    }

    companion object {
        const val DEFAULT_IDLE_THRESHOLD_MS = 2_000L
        const val MIN_WORD_LENGTH = 2
        const val MAX_WORD_LENGTH = 40
        private val WORD_JOINERS = setOf('\'', '’', '-')
    }
}

data class SessionSnapshot(
    val startedAt: Long,
    val endedAt: Long,
    val activeMs: Long,
    val chars: Int,
    val words: Int,
    val backspaces: Int,
    val language: String,
    val wordCounts: Map<String, Int>,
)

object Speed {
    /** Standard definition: one "word" is 5 characters, including spaces. */
    fun wpm(chars: Long, activeMs: Long): Double =
        if (activeMs <= 0) 0.0 else chars / 5.0 / (activeMs / 60_000.0)

    fun cpm(chars: Long, activeMs: Long): Double =
        if (activeMs <= 0) 0.0 else chars / (activeMs / 60_000.0)

    /** Share of keystrokes that were corrections. */
    fun correctionRate(chars: Long, backspaces: Long): Double {
        val total = chars + backspaces
        return if (total == 0L) 0.0 else backspaces.toDouble() / total
    }
}
