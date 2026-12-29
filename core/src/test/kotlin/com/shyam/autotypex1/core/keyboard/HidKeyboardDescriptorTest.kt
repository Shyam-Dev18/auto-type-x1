package com.shyam.autotypex1.core.keyboard

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HidKeyboardDescriptorTest {

    @Test
    fun `descriptor is 63 bytes`() {
        assertEquals(63, HidKeyboardDescriptor.DESCRIPTOR.size)
    }

    @Test
    fun `input and release reports are 8 bytes`() {
        assertEquals(8, HidKeyboardDescriptor.RELEASE_REPORT.size)
        assertArrayEquals(ByteArray(8), HidKeyboardDescriptor.RELEASE_REPORT)

        val report = HidKeyboardDescriptor.inputReport(
            modifiers = HidKeyboardDescriptor.MODIFIER_LEFT_SHIFT,
            usageId = 0x04
        )
        assertArrayEquals(byteArrayOf(0x02, 0x00, 0x04, 0x00, 0x00, 0x00, 0x00, 0x00), report)
    }

    @Test
    fun `caps lock detection checks bit 0x02`() {
        assertFalse(HidKeyboardDescriptor.isCapsLockOn(0x00))
        assertFalse(HidKeyboardDescriptor.isCapsLockOn(HidKeyboardDescriptor.LED_NUM_LOCK))
        assertTrue(HidKeyboardDescriptor.isCapsLockOn(HidKeyboardDescriptor.LED_CAPS_LOCK))
        assertTrue(HidKeyboardDescriptor.isCapsLockOn(0x03))
    }
}
