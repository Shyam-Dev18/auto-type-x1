package com.shyam.autotypex1.ui.typing

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import com.shyam.autotypex1.core.typing.TypingPlanner
import com.shyam.autotypex1.core.typing.TypingState
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Character ranges used to render completed, active-word, and upcoming script text.
 */
data class KaraokeHighlight(
    val completedEnd: Int,
    val activeWordRange: IntRange?,
    val upcomingStart: Int,
    val trackingOffset: Int?
)

/**
 * Computes [KaraokeHighlight] directly from [TypingState] progress without any independent timer.
 */
fun computeKaraokeHighlight(normalizedText: String, typingState: TypingState): KaraokeHighlight {
    val length = normalizedText.length
    if (length == 0) {
        return KaraokeHighlight(
            completedEnd = 0,
            activeWordRange = null,
            upcomingStart = 0,
            trackingOffset = null
        )
    }

    return when (typingState) {
        TypingState.Idle -> KaraokeHighlight(
            completedEnd = 0,
            activeWordRange = null,
            upcomingStart = 0,
            trackingOffset = null
        )

        is TypingState.Completed -> KaraokeHighlight(
            completedEnd = length,
            activeWordRange = null,
            upcomingStart = length,
            trackingOffset = length - 1
        )

        is TypingState.Starting,
        is TypingState.Typing,
        is TypingState.Paused,
        is TypingState.Interrupted,
        is TypingState.Stopped -> {
            val committed = when (typingState) {
                is TypingState.Starting -> typingState.committed
                is TypingState.Typing -> typingState.committed
                is TypingState.Paused -> typingState.committed
                is TypingState.Interrupted -> typingState.committed
                is TypingState.Stopped -> typingState.committed
                else -> 0
            }.coerceIn(0, length)

            if (committed >= length) {
                KaraokeHighlight(
                    completedEnd = length,
                    activeWordRange = null,
                    upcomingStart = length,
                    trackingOffset = length - 1
                )
            } else if (normalizedText[committed].isWhitespace()) {
                KaraokeHighlight(
                    completedEnd = committed,
                    activeWordRange = null,
                    upcomingStart = committed,
                    trackingOffset = committed
                )
            } else {
                var start = committed
                while (start > 0 && !normalizedText[start - 1].isWhitespace()) {
                    start--
                }
                var end = committed
                while (end < length && !normalizedText[end].isWhitespace()) {
                    end++
                }
                KaraokeHighlight(
                    completedEnd = start,
                    activeWordRange = start until end,
                    upcomingStart = end,
                    trackingOffset = start
                )
            }
        }
    }
}

/**
 * Displays the full script with karaoke-style active word highlighting and smooth line-centered scrolling.
 */
@Composable
fun KaraokeScriptText(
    scriptContent: String,
    typingState: TypingState,
    modifier: Modifier = Modifier,
    scrollState: ScrollState = rememberScrollState()
) {
    val normalizedText = remember(scriptContent) { TypingPlanner.normalize(scriptContent) }
    val highlight = remember(normalizedText, typingState) {
        computeKaraokeHighlight(normalizedText, typingState)
    }

    val completedColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
    val activeBgColor = MaterialTheme.colorScheme.primaryContainer
    val activeTextColor = MaterialTheme.colorScheme.onPrimaryContainer
    val upcomingColor = MaterialTheme.colorScheme.onSurface

    val annotated = remember(normalizedText, highlight, completedColor, activeBgColor, activeTextColor, upcomingColor) {
        buildAnnotatedString {
            if (highlight.completedEnd > 0) {
                withStyle(SpanStyle(color = completedColor)) {
                    append(normalizedText.substring(0, highlight.completedEnd))
                }
            }
            val active = highlight.activeWordRange
            if (active != null) {
                withStyle(
                    SpanStyle(
                        background = activeBgColor,
                        color = activeTextColor,
                        fontWeight = FontWeight.SemiBold
                    )
                ) {
                    append(normalizedText.substring(active.first, active.last + 1))
                }
            }
            if (highlight.upcomingStart < normalizedText.length) {
                withStyle(SpanStyle(color = upcomingColor)) {
                    append(normalizedText.substring(highlight.upcomingStart))
                }
            }
        }
    }

    var textLayoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }
    var viewportHeightPx by remember { mutableIntStateOf(0) }

    val activeLine = remember(textLayoutResult, highlight.trackingOffset) {
        val layout = textLayoutResult ?: return@remember null
        val offset = highlight.trackingOffset ?: return@remember null
        val clamped = offset.coerceIn(0, layout.layoutInput.text.length)
        layout.getLineForOffset(clamped)
    }

    LaunchedEffect(activeLine, viewportHeightPx) {
        val layout = textLayoutResult ?: return@LaunchedEffect
        val line = activeLine ?: return@LaunchedEffect
        if (viewportHeightPx <= 0) return@LaunchedEffect
        val lineTop = layout.getLineTop(line)
        val lineBottom = layout.getLineBottom(line)
        val lineCenter = (lineTop + lineBottom) / 2f
        val targetScroll = (lineCenter - viewportHeightPx / 2f)
            .roundToInt()
            .coerceIn(0, scrollState.maxValue)
        if (abs(scrollState.value - targetScroll) > SCROLL_THRESHOLD_PX) {
            scrollState.animateScrollTo(
                value = targetScroll,
                animationSpec = tween(durationMillis = SCROLL_ANIMATION_MS, easing = FastOutSlowInEasing)
            )
        }
    }

    Box(
        modifier = modifier
            .onSizeChanged { viewportHeightPx = it.height }
            .verticalScroll(scrollState)
    ) {
        Text(
            text = annotated,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = FontFamily.Monospace
            ),
            overflow = TextOverflow.Clip,
            onTextLayout = { textLayoutResult = it },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

private const val SCROLL_THRESHOLD_PX = 4
private const val SCROLL_ANIMATION_MS = 250
