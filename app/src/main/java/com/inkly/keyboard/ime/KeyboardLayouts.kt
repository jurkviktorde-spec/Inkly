package com.inkly.keyboard.ime

sealed interface KeyAction {
    data class Text(val text: String) : KeyAction
    data object Shift : KeyAction
    data object Backspace : KeyAction
    data object Enter : KeyAction
    data object Space : KeyAction
    data object SwitchLanguage : KeyAction
    data object ShowSymbols : KeyAction
    data object ShowMoreSymbols : KeyAction
    data object ShowLetters : KeyAction
    /** Empty space used to indent a row. */
    data object Gap : KeyAction
}

/**
 * @param longPress text committed on long press; also shown as a small hint on the key.
 */
data class Key(
    val action: KeyAction,
    val weight: Float = 1f,
    val longPress: String? = null,
)

enum class Language(val code: String, val spaceLabel: String, val lettersLabel: String) {
    EN("en", "English", "ABC"),
    RU("ru", "Русский", "АБВ");

    fun next(): Language = entries[(ordinal + 1) % entries.size]

    companion object {
        fun fromCode(code: String): Language = entries.firstOrNull { it.code == code } ?: RU
    }
}

enum class Page { LETTERS, SYMBOLS, MORE_SYMBOLS }

object KeyboardLayouts {
    private const val DIGITS = "1234567890"

    private fun letters(row: String, hints: String? = null, longPress: Map<Char, String> = emptyMap()) =
        row.mapIndexed { i, c ->
            Key(KeyAction.Text(c.toString()), longPress = longPress[c] ?: hints?.getOrNull(i)?.toString())
        }

    private fun symbols(row: String) = row.map { Key(KeyAction.Text(it.toString())) }

    private fun bottomRow(page: Page) = listOf(
        if (page == Page.LETTERS) Key(KeyAction.ShowSymbols, 1.5f) else Key(KeyAction.ShowLetters, 1.5f),
        Key(KeyAction.Text(","), longPress = "!"),
        Key(KeyAction.SwitchLanguage),
        Key(KeyAction.Space, 4.5f),
        Key(KeyAction.Text("."), longPress = "?"),
        Key(KeyAction.Enter, 1.5f),
    )

    private val english = listOf(
        letters("qwertyuiop", DIGITS),
        listOf(Key(KeyAction.Gap, 0.5f)) + letters("asdfghjkl") + Key(KeyAction.Gap, 0.5f),
        listOf(Key(KeyAction.Shift, 1.5f)) + letters("zxcvbnm") + Key(KeyAction.Backspace, 1.5f),
        bottomRow(Page.LETTERS),
    )

    private val russian = listOf(
        letters("йцукенгшщзх", DIGITS, mapOf('е' to "ё", 'х' to "ъ")),
        letters("фывапролджэ"),
        listOf(Key(KeyAction.Shift, 1.5f)) + letters("ячсмитьбю", longPress = mapOf('ь' to "ъ")) +
            Key(KeyAction.Backspace, 1.5f),
        bottomRow(Page.LETTERS),
    )

    private val symbols = listOf(
        symbols("1234567890"),
        symbols("@#₽\$_&-+()"),
        listOf(Key(KeyAction.ShowMoreSymbols, 1.5f)) + symbols("*\"':;!?/") + Key(KeyAction.Backspace, 1.5f),
        bottomRow(Page.SYMBOLS),
    )

    private val moreSymbols = listOf(
        symbols("~`|•√π÷×¶∆"),
        symbols("€£¥^°={}\\%"),
        listOf(Key(KeyAction.ShowSymbols, 1.5f)) + symbols("©®™[]<>…") + Key(KeyAction.Backspace, 1.5f),
        bottomRow(Page.MORE_SYMBOLS),
    )

    fun rows(page: Page, language: Language): List<List<Key>> = when (page) {
        Page.LETTERS -> if (language == Language.RU) russian else english
        Page.SYMBOLS -> symbols
        Page.MORE_SYMBOLS -> moreSymbols
    }
}
