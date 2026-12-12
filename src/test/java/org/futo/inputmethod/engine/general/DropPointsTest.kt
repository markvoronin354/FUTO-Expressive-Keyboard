package org.futo.inputmethod.engine.general

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DropPointsTest {
    private val text = "Don't stop, e-mail me."

    @Test
    fun wordEdgesAreDropPoints() {
        assertTrue(DropPoints.isDropPoint(text, 0))
        assertTrue(DropPoints.isDropPoint(text, 5))  // after "Don't"
        assertTrue(DropPoints.isDropPoint(text, 6))  // before "stop"
        assertTrue(DropPoints.isDropPoint(text, 10)) // between "stop" and ","
        assertTrue(DropPoints.isDropPoint(text, 11)) // between "," and " "
        assertTrue(DropPoints.isDropPoint(text, text.length))
    }

    @Test
    fun insideWordsIsNot() {
        assertFalse(DropPoints.isDropPoint(text, 2))  // "Do|n't"
        assertFalse(DropPoints.isDropPoint(text, 3))  // "Don|'t": apostrophe is part of the word
        assertFalse(DropPoints.isDropPoint(text, 13)) // "e|-mail"
        assertFalse(DropPoints.isDropPoint(text, 14)) // "e-|mail"
    }

    @Test
    fun emojiIsNeverSplit() {
        val emoji = "a 😀 b"
        assertFalse(DropPoints.isDropPoint(emoji, 3))
        assertTrue(DropPoints.isDropPoint(emoji, 2))
        assertTrue(DropPoints.isDropPoint(emoji, 4))
    }

    @Test
    fun nearestSnapsToTheCloserEdge() {
        // "stop" is 6..10
        assertEquals(6, DropPoints.nearest(text, 7, forward = true))
        assertEquals(10, DropPoints.nearest(text, 9, forward = false))
        // A tie goes the way the finger is moving
        assertEquals(10, DropPoints.nearest(text, 8, forward = true))
        assertEquals(6, DropPoints.nearest(text, 8, forward = false))
    }
}
