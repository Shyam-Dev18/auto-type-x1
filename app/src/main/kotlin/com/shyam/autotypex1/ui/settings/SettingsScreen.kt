package com.shyam.autotypex1.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shyam.autotypex1.R
import com.shyam.autotypex1.core.typing.TypingPreset
import com.shyam.autotypex1.core.typing.TypingSettings
import com.shyam.autotypex1.data.ThemeMode
import com.shyam.autotypex1.ui.components.AppBarTitle
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Settings screen: theme segmented control, human typing presets & sliders, About (with MIT licences), and Privacy Policy.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    onThemeSelected: (ThemeMode) -> Unit,
    onPresetSelected: (TypingPreset) -> Unit,
    onTypingSettingsChanged: (TypingSettings) -> Unit,
    onResetToDefaults: () -> Unit,
    onAboutClick: () -> Unit,
    onPrivacyPolicyClick: () -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val themeOptions = listOf(
        ThemeMode.LIGHT to stringResource(R.string.theme_light),
        ThemeMode.DARK to stringResource(R.string.theme_dark),
        ThemeMode.SYSTEM to stringResource(R.string.theme_system)
    )

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { AppBarTitle(text = stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_back),
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = stringResource(R.string.settings_theme_section),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                themeOptions.forEachIndexed { index, (mode, label) ->
                    SegmentedButton(
                        selected = uiState.themeMode == mode,
                        onClick = { onThemeSelected(mode) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = themeOptions.size),
                        icon = {}
                    ) {
                        Text(
                            text = label,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            TypingSettingsSection(
                settings = uiState.typingSettings,
                activePreset = uiState.activePreset,
                onPresetSelected = onPresetSelected,
                onTypingSettingsChanged = onTypingSettingsChanged,
                onResetToDefaults = onResetToDefaults
            )

            SettingsNavigationCard(
                title = stringResource(R.string.settings_about_section),
                subtitle = stringResource(R.string.settings_about_subtitle),
                onClick = onAboutClick
            )

            SettingsNavigationCard(
                title = stringResource(R.string.settings_privacy_section),
                subtitle = stringResource(R.string.settings_privacy_subtitle),
                onClick = onPrivacyPolicyClick
            )
        }
    }
}

@Composable
private fun SettingsNavigationCard(
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TypingSettingsSection(
    settings: TypingSettings,
    activePreset: TypingPreset?,
    onPresetSelected: (TypingPreset) -> Unit,
    onTypingSettingsChanged: (TypingSettings) -> Unit,
    onResetToDefaults: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.settings_typing_section),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
            if (activePreset == null) {
                Text(
                    text = stringResource(R.string.preset_custom),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            TypingPreset.entries.forEach { preset ->
                FilterChip(
                    selected = activePreset == preset,
                    onClick = { onPresetSelected(preset) },
                    label = { Text(text = preset.label) }
                )
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant
            )
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                WpmRangeSliderRow(settings = settings, onCommit = onTypingSettingsChanged)

                PercentSliderRow(
                    title = stringResource(R.string.setting_timing_jitter),
                    value = settings.timingJitter,
                    maxFraction = TypingSettings.MAX_JITTER,
                    onCommit = { onTypingSettingsChanged(settings.copy(timingJitter = it)) }
                )

                PercentSliderRow(
                    title = stringResource(R.string.setting_typo_rate),
                    value = settings.typoRate,
                    maxFraction = TypingSettings.MAX_TYPO_RATE,
                    onCommit = { onTypingSettingsChanged(settings.copy(typoRate = it)) }
                )

                IntSliderRow(
                    title = stringResource(R.string.setting_word_boundary_delay),
                    value = settings.wordBoundaryDelayMs,
                    valueRange = 0f..TypingSettings.MAX_WORD_BOUNDARY_MS.toFloat(),
                    unit = "ms",
                    onCommit = { onTypingSettingsChanged(settings.copy(wordBoundaryDelayMs = it)) }
                )

                MultiplierSliderRow(
                    title = stringResource(R.string.setting_punctuation_multiplier),
                    value = settings.punctuationMultiplier,
                    onCommit = { onTypingSettingsChanged(settings.copy(punctuationMultiplier = it)) }
                )

                PercentSliderRow(
                    title = stringResource(R.string.setting_thinking_pause_prob),
                    value = settings.thinkingPauseProbability,
                    maxFraction = TypingSettings.MAX_THINKING_PROB,
                    onCommit = { onTypingSettingsChanged(settings.copy(thinkingPauseProbability = it)) }
                )

                PercentSliderRow(
                    title = stringResource(R.string.setting_burst_variation),
                    value = settings.burstVariation,
                    maxFraction = TypingSettings.MAX_BURST_VARIATION,
                    onCommit = { onTypingSettingsChanged(settings.copy(burstVariation = it)) }
                )

                CorrectionPauseRangeSliderRow(settings = settings, onCommit = onTypingSettingsChanged)

                OutlinedButton(
                    onClick = onResetToDefaults,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Text(text = stringResource(R.string.action_reset_defaults))
                }
            }
        }
    }
}

@Composable
private fun WpmRangeSliderRow(
    settings: TypingSettings,
    onCommit: (TypingSettings) -> Unit
) {
    var range by remember(settings.minWpm, settings.maxWpm) {
        mutableStateOf(settings.minWpm.toFloat()..settings.maxWpm.toFloat())
    }
    val lo = range.start.roundToInt()
    val hi = range.endInclusive.roundToInt()
    Column {
        SliderHeader(
            title = stringResource(R.string.setting_speed_wpm),
            valueLabel = "$lo–$hi WPM"
        )
        RangeSlider(
            value = range,
            onValueChange = { range = it },
            valueRange = TypingSettings.MIN_WPM.toFloat()..TypingSettings.MAX_WPM.toFloat(),
            onValueChangeFinished = {
                onCommit(
                    settings.copy(
                        minWpm = range.start.roundToInt(),
                        maxWpm = range.endInclusive.roundToInt()
                    )
                )
            }
        )
    }
}

@Composable
private fun CorrectionPauseRangeSliderRow(
    settings: TypingSettings,
    onCommit: (TypingSettings) -> Unit
) {
    var range by remember(settings.correctionPauseMinMs, settings.correctionPauseMaxMs) {
        mutableStateOf(settings.correctionPauseMinMs.toFloat()..settings.correctionPauseMaxMs.toFloat())
    }
    val lo = range.start.roundToInt()
    val hi = range.endInclusive.roundToInt()
    Column {
        SliderHeader(
            title = stringResource(R.string.setting_correction_pause),
            valueLabel = "$lo–$hi ms"
        )
        RangeSlider(
            value = range,
            onValueChange = { range = it },
            valueRange = TypingSettings.MIN_CORRECTION_PAUSE_MS.toFloat()..TypingSettings.MAX_CORRECTION_PAUSE_MS.toFloat(),
            onValueChangeFinished = {
                onCommit(
                    settings.copy(
                        correctionPauseMinMs = range.start.roundToInt(),
                        correctionPauseMaxMs = range.endInclusive.roundToInt()
                    )
                )
            }
        )
    }
}

@Composable
private fun PercentSliderRow(
    title: String,
    value: Double,
    maxFraction: Double,
    onCommit: (Double) -> Unit
) {
    var sliderVal by remember(value) { mutableFloatStateOf(value.toFloat()) }
    val percent = (sliderVal * 100f).roundToInt()
    Column {
        SliderHeader(title = title, valueLabel = "$percent%")
        Slider(
            value = sliderVal,
            onValueChange = { sliderVal = it },
            valueRange = 0f..maxFraction.toFloat(),
            onValueChangeFinished = { onCommit(sliderVal.toDouble()) }
        )
    }
}

@Composable
private fun IntSliderRow(
    title: String,
    value: Int,
    valueRange: ClosedFloatingPointRange<Float>,
    unit: String,
    onCommit: (Int) -> Unit
) {
    var sliderVal by remember(value) { mutableFloatStateOf(value.toFloat()) }
    val intVal = sliderVal.roundToInt()
    Column {
        SliderHeader(title = title, valueLabel = "$intVal $unit")
        Slider(
            value = sliderVal,
            onValueChange = { sliderVal = it },
            valueRange = valueRange,
            onValueChangeFinished = { onCommit(intVal) }
        )
    }
}

@Composable
private fun MultiplierSliderRow(
    title: String,
    value: Double,
    onCommit: (Double) -> Unit
) {
    var sliderVal by remember(value) { mutableFloatStateOf(value.toFloat()) }
    val rounded = (sliderVal * 10f).roundToInt() / 10.0
    Column {
        SliderHeader(
            title = title,
            valueLabel = String.format(Locale.US, "%.1fx", rounded)
        )
        Slider(
            value = sliderVal,
            onValueChange = { sliderVal = it },
            valueRange = TypingSettings.MIN_PUNCT_MULT.toFloat()..TypingSettings.MAX_PUNCT_MULT.toFloat(),
            onValueChangeFinished = { onCommit(rounded) }
        )
    }
}

@Composable
private fun SliderHeader(title: String, valueLabel: String) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
}
