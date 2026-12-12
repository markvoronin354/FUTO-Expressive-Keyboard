package org.futo.inputmethod.engine.general

/**
 * Drag Selected Text: where dragged text may land. Dropping in the middle of a word splits it, so
 * the drop cursor snaps to the edges of words, spaces and punctuation instead.
 */
object DropPoints {
    private const val SPACE = 0
    private const val WORD = 1
    private const val OTHER = 2

    private fun kind(text: CharSequence, i: Int): Int {
        val c = text[i]
        return when {
            c.isWhitespace() -> SPACE
            c.isLetterOrDigit() || c == '_' -> WORD
            // An apostrophe or hyphen between letters is part of the word ("don't", "e-mail")
            (c == '\'' || c == '’' || c == '-') && i > 0 && i + 1 < text.length
                    && text[i - 1].isLetterOrDigit() && text[i + 1].isLetterOrDigit() -> WORD
            // The halves of an emoji or other surrogate pair are never split
            Character.isLowSurrogate(c) -> if (i > 0) kind(text, i - 1) else OTHER
            else -> OTHER
        }
    }

    /** Whether text can be dropped at [i] (0..length) without splitting a word. */
    fun isDropPoint(text: CharSequence, i: Int): Boolean {
        if (i <= 0 || i >= text.length) return i == 0 || i == text.length
        if (Character.isLowSurrogate(text[i])) return false
        val a = kind(text, i - 1)
        val b = kind(text, i)
        return a != b || a == OTHER
    }

    /** The drop point closest to [i]; on a tie, the one in the direction of travel ([forward]). */
    fun nearest(text: CharSequence, i: Int, forward: Boolean): Int {
        val at = i.coerceIn(0, text.length)
        for (d in 0..text.length) {
            val first = if (forward) at + d else at - d
            val second = if (forward) at - d else at + d
            if (first in 0..text.length && isDropPoint(text, first)) return first
            if (second in 0..text.length && isDropPoint(text, second)) return second
        }
        return at
    }
}
