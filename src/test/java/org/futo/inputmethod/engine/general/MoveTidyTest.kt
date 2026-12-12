package org.futo.inputmethod.engine.general

import org.junit.Assert.assertEquals
import org.junit.Test

class MoveTidyTest {
    /** Moves [len] chars at [from] to [to] (index in the text without them), then tidies. */
    private fun move(text: String, from: Int, len: Int, to: Int): String {
        val moved = text.substring(from, from + len)
        val rest = text.removeRange(from, from + len)
        val after = rest.substring(0, to) + moved + rest.substring(to)
        return MoveTidy.applied(after, MoveTidy.edits(after, to, len, from))
    }

    @Test
    fun movingAWordForwardKeepsSingleSpaces() {
        // "quick" dragged to just before "fox"
        assertEquals("the brown quick fox", move("the quick brown fox", 4, 5, 10))
    }

    @Test
    fun movingAWordBackKeepsSingleSpaces() {
        // "fox" dragged to just after "the "
        assertEquals("the fox quick brown", move("the quick brown fox", 16, 3, 4))
    }

    @Test
    fun noSpaceLeftBeforePunctuation() {
        // "now" dragged to the start
        assertEquals("now come here.", move("come here now.", 10, 3, 0))
    }

    @Test
    fun wordLandingAfterPunctuationGetsASpace() {
        // Yes dragged to just after the full stop
        assertEquals("done. Yes it is", move("Yes done. it is", 0, 3, 6))
    }

    @Test
    fun selectionWithOuterSpacesIsLeftAlone() {
        assertEquals(emptyList<MoveTidy.Edit>(), MoveTidy.edits("a b c", 1, 2, 0))
    }
}
