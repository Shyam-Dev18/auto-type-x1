package com.shyam.autotypex1.core.keyboard

/**
 * Key stroke representation for a single HID input report.
 */
data class HidKeyStroke(
    val modifiers: Byte,
    val usageId: Byte
) {
    fun toInputReport(): ByteArray = HidKeyboardDescriptor.inputReport(modifiers, usageId)
}

/**
 * Result of mapping a character to a US QWERTY HID keystroke.
 */
sealed interface KeyMappingResult {
    data class Key(val stroke: HidKeyStroke) : KeyMappingResult
    data object Ignored : KeyMappingResult
    data class Unsupported(val char: Char) : KeyMappingResult
}

/**
 * Maps characters and special keys to US QWERTY HID usage IDs and modifiers.
 */
object UsQwertyKeyMap {

    const val KEY_ENTER: Byte = 0x28
    const val KEY_ESC: Byte = 0x29
    const val KEY_BACKSPACE: Byte = 0x2A
    const val KEY_TAB: Byte = 0x2B
    const val KEY_SPACE: Byte = 0x2C
    const val KEY_CAPS_LOCK: Byte = 0x39

    const val KEY_F1: Byte = 0x3A
    const val KEY_F12: Byte = 0x45
    const val KEY_PRTSC: Byte = 0x46
    const val KEY_SCROLL_LOCK: Byte = 0x47
    const val KEY_PAUSE: Byte = 0x48
    const val KEY_INSERT: Byte = 0x49
    const val KEY_HOME: Byte = 0x4A
    const val KEY_PAGE_UP: Byte = 0x4B
    const val KEY_DELETE: Byte = 0x4C
    const val KEY_END: Byte = 0x4D
    const val KEY_PAGE_DOWN: Byte = 0x4E
    const val KEY_RIGHT: Byte = 0x4F
    const val KEY_LEFT: Byte = 0x50
    const val KEY_DOWN: Byte = 0x51
    const val KEY_UP: Byte = 0x52

    private val unshiftedSymbols: Map<Char, Byte> = mapOf(
        ' ' to KEY_SPACE,
        '\n' to KEY_ENTER,
        '\t' to KEY_TAB,
        '0' to 0x27,
        '-' to 0x2D,
        '=' to 0x2E,
        '[' to 0x2F,
        ']' to 0x30,
        '\\' to 0x31,
        ';' to 0x33,
        '\'' to 0x34,
        '`' to 0x35,
        ',' to 0x36,
        '.' to 0x37,
        '/' to 0x38
    )

    private val shiftedSymbols: Map<Char, Byte> = mapOf(
        '!' to 0x1E,
        '@' to 0x1F,
        '#' to 0x20,
        '$' to 0x21,
        '%' to 0x22,
        '^' to 0x23,
        '&' to 0x24,
        '*' to 0x25,
        '(' to 0x26,
        ')' to 0x27,
        '_' to 0x2D,
        '+' to 0x2E,
        '{' to 0x2F,
        '}' to 0x30,
        '|' to 0x31,
        ':' to 0x33,
        '"' to 0x34,
        '~' to 0x35,
        '<' to 0x36,
        '>' to 0x37,
        '?' to 0x38
    )

    fun mapChar(char: Char, capsLockOn: Boolean = false): KeyMappingResult {
        if (char == '\r') {
            return KeyMappingResult.Ignored
        }

        if (char in 'a'..'z') {
            val usageId = (0x04 + (char - 'a')).toByte()
            val modifiers = if (capsLockOn) {
                HidKeyboardDescriptor.MODIFIER_LEFT_SHIFT
            } else {
                HidKeyboardDescriptor.MODIFIER_NONE
            }
            return KeyMappingResult.Key(HidKeyStroke(modifiers, usageId))
        }

        if (char in 'A'..'Z') {
            val usageId = (0x04 + (char - 'A')).toByte()
            val modifiers = if (capsLockOn) {
                HidKeyboardDescriptor.MODIFIER_NONE
            } else {
                HidKeyboardDescriptor.MODIFIER_LEFT_SHIFT
            }
            return KeyMappingResult.Key(HidKeyStroke(modifiers, usageId))
        }

        if (char in '1'..'9') {
            val usageId = (0x1E + (char - '1')).toByte()
            return KeyMappingResult.Key(
                HidKeyStroke(HidKeyboardDescriptor.MODIFIER_NONE, usageId)
            )
        }

        unshiftedSymbols[char]?.let { usageId ->
            return KeyMappingResult.Key(
                HidKeyStroke(HidKeyboardDescriptor.MODIFIER_NONE, usageId)
            )
        }

        shiftedSymbols[char]?.let { usageId ->
            return KeyMappingResult.Key(
                HidKeyStroke(HidKeyboardDescriptor.MODIFIER_LEFT_SHIFT, usageId)
            )
        }

        return KeyMappingResult.Unsupported(char)
    }

    fun mapString(text: String, capsLockOn: Boolean = false): Result<List<HidKeyStroke>> {
        val strokes = ArrayList<HidKeyStroke>(text.length)
        for (char in text) {
            when (val result = mapChar(char, capsLockOn)) {
                is KeyMappingResult.Key -> strokes.add(result.stroke)
                KeyMappingResult.Ignored -> Unit
                is KeyMappingResult.Unsupported -> {
                    return Result.failure(
                        IllegalArgumentException("Unsupported character: '$char' (U+${char.code.toString(16).uppercase()})")
                    )
                }
            }
        }
        return Result.success(strokes)
    }
}
