package com.shyam.autotypex1.ui.typing

import com.shyam.autotypex1.core.typing.TypingState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class KaraokeScriptHighlightTest {

    @Test
    fun idleHighlightsNothing() {
        val result = computeKaraokeHighlight("Hello world", TypingState.Idle)
        assertEquals(0, result.completedEnd)
        assertNull(result.activeWordRange)
        assertEquals(0, result.upcomingStart)
        assertNull(result.trackingOffset)
    }

    @Test
    fun startingHighlightsFirstWord() {
        val result = computeKaraokeHighlight("Hello world", TypingState.Starting(committed = 0, total = 11))
        assertEquals(0, result.completedEnd)
        assertEquals(0..4, result.activeWordRange)
        assertEquals(5, result.upcomingStart)
        assertEquals(0, result.trackingOffset)
    }

    @Test
    fun midWordHighlightsEntireWordIncludingPunctuation() {
        val text = "Hello, world!\nNext line"
        // committed = 8 is 'o' in "world!"
        val result = computeKaraokeHighlight(text, TypingState.Typing(committed = 8, total = text.length))
        assertEquals(7, result.completedEnd)
        assertEquals(7..12, result.activeWordRange)
        assertEquals(13, result.upcomingStart)
        assertEquals(7, result.trackingOffset)
    }

    @Test
    fun whitespaceBetweenWordsMarksPreviousWordCompleted() {
        val text = "Hello world"
        // committed = 5 is ' '
        val result = computeKaraokeHighlight(text, TypingState.Typing(committed = 5, total = text.length))
        assertEquals(5, result.completedEnd)
        assertNull(result.activeWordRange)
        assertEquals(5, result.upcomingStart)
        assertEquals(5, result.trackingOffset)
    }

    @Test
    fun newlineMarksLineCompletedAndTracksNewline() {
        val text = "abc\ndef"
        val result = computeKaraokeHighlight(text, TypingState.Paused(committed = 3, total = text.length))
        assertEquals(3, result.completedEnd)
        assertNull(result.activeWordRange)
        assertEquals(3, result.upcomingStart)
        assertEquals(3, result.trackingOffset)

        val nextLine = computeKaraokeHighlight(text, TypingState.Typing(committed = 4, total = text.length))
        assertEquals(4, nextLine.completedEnd)
        assertEquals(4..6, nextLine.activeWordRange)
        assertEquals(7, nextLine.upcomingStart)
        assertEquals(4, nextLine.trackingOffset)
    }

    @Test
    fun backspaceRegressionMovesHighlightBackward() {
        val text = "first second"
        val ahead = computeKaraokeHighlight(text, TypingState.Typing(committed = 6, total = text.length))
        assertEquals(6..11, ahead.activeWordRange)

        val backedUp = computeKaraokeHighlight(text, TypingState.Typing(committed = 4, total = text.length))
        assertEquals(0..4, backedUp.activeWordRange)
    }

    @Test
    fun completedMarksEntireTextCompleted() {
        val text = "Done!"
        val result = computeKaraokeHighlight(text, TypingState.Completed(total = text.length))
        assertEquals(text.length, result.completedEnd)
        assertNull(result.activeWordRange)
        assertEquals(text.length, result.upcomingStart)
    }
}
