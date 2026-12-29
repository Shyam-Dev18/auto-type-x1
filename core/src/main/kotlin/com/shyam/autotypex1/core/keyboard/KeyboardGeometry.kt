/*
 * Physical US QWERTY layout geometry, finger assignments, and neighbour lookup.
 */
package com.shyam.autotypex1.core.keyboard

import kotlin.math.abs

/**
 * Physical key positions, finger assignments, and neighbour keys for timing and typo modeling.
 */
object KeyboardGeometry {

    private val rows = listOf(
        "1234567890-=" to 0.0,
        "qwertyuiop[]" to 0.5,
        "asdfghjkl;'" to 0.75,
        "zxcvbnm,./" to 1.25
    )

    private val positions: Map<Char, Pair<Double, Int>> = buildMap {
        rows.forEachIndexed { y, (keys, offset) ->
            keys.forEachIndexed { x, c -> put(c, (x + offset) to y) }
        }
    }

    private val fingerColumns = listOf(
        "1qaz",
        "2wsx",
        "3edc",
        "4rfv5tgb",
        "6yhn7ujm",
        "8ik,",
        "9ol.",
        "0p;/-['=]"
    )

    fun position(c: Char): Pair<Double, Int>? = positions[c.lowercaseChar()]

    /** 0..3 left hand, 4..7 right hand, null for space and others. */
    fun finger(c: Char): Int? = fingerColumns.indexOfFirst { c.lowercaseChar() in it }.takeIf { it >= 0 }

    /** Keys physically next to [c] with the same case, restricted to supported US QWERTY letters/digits. */
    fun neighbours(c: Char): List<Char> {
        val (x, y) = position(c) ?: return emptyList()
        return positions.filter { (k, p) ->
            k != c.lowercaseChar() &&
                k.isLetterOrDigit() &&
                k.isDigit() == c.isDigit() &&
                abs(p.second - y) <= 1 &&
                abs(p.first - x) <= 1.0 &&
                UsQwertyKeyMap.mapChar(k) is KeyMappingResult.Key
        }.keys.map { if (c.isUpperCase()) it.uppercaseChar() else it }
    }
}
