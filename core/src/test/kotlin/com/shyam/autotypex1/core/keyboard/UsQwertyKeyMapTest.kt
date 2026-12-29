package com.shyam.autotypex1.core.keyboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UsQwertyKeyMapTest {

    @Test
    fun `every printable ASCII character maps to a valid keystroke`() {
        for (code in 0x20..0x7E) {
            val ch = code.toChar()
            val result = UsQwertyKeyMap.mapChar(ch)
            assertTrue("Expected Key for '$ch' ($code), got $result", result is KeyMappingResult.Key)
        }
    }

    @Test
    fun `newline tab and carriage return behave as specified`() {
        assertEquals(
            KeyMappingResult.Key(HidKeyStroke(HidKeyboardDescriptor.MODIFIER_NONE, 0x28)),
            UsQwertyKeyMap.mapChar('\n')
        )
        assertEquals(
            KeyMappingResult.Key(HidKeyStroke(HidKeyboardDescriptor.MODIFIER_NONE, 0x2B)),
            UsQwertyKeyMap.mapChar('\t')
        )
        assertEquals(
            KeyMappingResult.Ignored,
            UsQwertyKeyMap.mapChar('\r')
        )
    }

    @Test
    fun `caps lock inverts shift for letters only`() {
        assertEquals(
            KeyMappingResult.Key(HidKeyStroke(HidKeyboardDescriptor.MODIFIER_LEFT_SHIFT, 0x04)),
            UsQwertyKeyMap.mapChar('a', capsLockOn = true)
        )
        assertEquals(
            KeyMappingResult.Key(HidKeyStroke(HidKeyboardDescriptor.MODIFIER_NONE, 0x04)),
            UsQwertyKeyMap.mapChar('A', capsLockOn = true)
        )
        assertEquals(
            KeyMappingResult.Key(HidKeyStroke(HidKeyboardDescriptor.MODIFIER_NONE, 0x1E)),
            UsQwertyKeyMap.mapChar('1', capsLockOn = true)
        )
        assertEquals(
            KeyMappingResult.Key(HidKeyStroke(HidKeyboardDescriptor.MODIFIER_LEFT_SHIFT, 0x1E)),
            UsQwertyKeyMap.mapChar('!', capsLockOn = true)
        )
    }

    @Test
    fun `unsupported character returns explicit error`() {
        val charResult = UsQwertyKeyMap.mapChar('é')
        assertTrue(charResult is KeyMappingResult.Unsupported)
        assertEquals('é', (charResult as KeyMappingResult.Unsupported).char)

        val stringResult = UsQwertyKeyMap.mapString("Hello €")
        assertTrue(stringResult.isFailure)
    }

    @Test
    fun `mapString maps Hello 123 exclamation`() {
        val result = UsQwertyKeyMap.mapString("Hello 123!")
        assertTrue(result.isSuccess)
        val strokes = result.getOrThrow()
        assertEquals(10, strokes.size)
        assertEquals(HidKeyStroke(HidKeyboardDescriptor.MODIFIER_LEFT_SHIFT, 0x0B), strokes[0]) // H
        assertEquals(HidKeyStroke(HidKeyboardDescriptor.MODIFIER_NONE, 0x2C), strokes[5]) // space
        assertEquals(HidKeyStroke(HidKeyboardDescriptor.MODIFIER_LEFT_SHIFT, 0x1E), strokes[9]) // !
    }
}
