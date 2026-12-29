package com.shyam.autotypex1.core.keyboard

/**
 * Standard 63-byte USB/Bluetooth HID keyboard report descriptor (no report ID).
 */
object HidKeyboardDescriptor {

    const val INPUT_REPORT_SIZE = 8
    const val OUTPUT_REPORT_SIZE = 1

    const val LED_NUM_LOCK: Byte = 0x01
    const val LED_CAPS_LOCK: Byte = 0x02

    const val MODIFIER_NONE: Byte = 0x00
    const val MODIFIER_LEFT_CTRL: Byte = 0x01
    const val MODIFIER_LEFT_SHIFT: Byte = 0x02
    const val MODIFIER_LEFT_ALT: Byte = 0x04
    const val MODIFIER_LEFT_GUI: Byte = 0x08
    const val MODIFIER_RIGHT_CTRL: Byte = 0x10
    const val MODIFIER_RIGHT_SHIFT: Byte = 0x20
    const val MODIFIER_RIGHT_ALT: Byte = 0x40
    const val MODIFIER_RIGHT_GUI: Byte = 0x80.toByte()

    val DESCRIPTOR: ByteArray = byteArrayOf(
        0x05, 0x01, 0x09, 0x06, 0xA1.toByte(), 0x01,
        0x05, 0x07, 0x19, 0xE0.toByte(), 0x29, 0xE7.toByte(),
        0x15, 0x00, 0x25, 0x01, 0x75, 0x01,
        0x95.toByte(), 0x08, 0x81.toByte(), 0x02,
        0x95.toByte(), 0x01, 0x75, 0x08, 0x81.toByte(), 0x01,
        0x95.toByte(), 0x05, 0x75, 0x01, 0x05, 0x08,
        0x19, 0x01, 0x29, 0x05, 0x91.toByte(), 0x02,
        0x95.toByte(), 0x01, 0x75, 0x03, 0x91.toByte(), 0x01,
        0x95.toByte(), 0x06, 0x75, 0x08, 0x15, 0x00,
        0x25, 0x65, 0x05, 0x07, 0x19, 0x00,
        0x29, 0x65, 0x81.toByte(), 0x00,
        0xC0.toByte()
    )

    val RELEASE_REPORT: ByteArray = ByteArray(INPUT_REPORT_SIZE)

    fun inputReport(modifiers: Byte, usageId: Byte): ByteArray {
        return byteArrayOf(modifiers, 0x00, usageId, 0x00, 0x00, 0x00, 0x00, 0x00)
    }

    fun isCapsLockOn(ledState: Byte): Boolean {
        return (ledState.toInt() and LED_CAPS_LOCK.toInt()) != 0
    }
}
