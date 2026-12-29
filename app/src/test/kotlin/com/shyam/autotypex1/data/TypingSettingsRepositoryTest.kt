package com.shyam.autotypex1.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.shyam.autotypex1.core.typing.TypingPreset
import com.shyam.autotypex1.core.typing.TypingSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class TypingSettingsRepositoryTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("autotype_typing_settings_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    @Test
    fun `sanitizes out of range settings on save and load`() {
        val repo = SharedPrefsTypingSettingsRepository(context)
        repo.update(
            TypingSettings(
                minWpm = 1,
                maxWpm = 999,
                timingJitter = 2.0,
                typoRate = 0.9,
                wordBoundaryDelayMs = 9000,
                punctuationMultiplier = 10.0,
                thinkingPauseProbability = -1.0,
                burstVariation = 1.5,
                correctionPauseMinMs = 4000,
                correctionPauseMaxMs = 1000
            )
        )

        val loaded = SharedPrefsTypingSettingsRepository(context).settings.value
        assertEquals(5, loaded.minWpm)
        assertEquals(500, loaded.maxWpm)
        assertEquals(1.0, loaded.timingJitter, 0.0001)
        assertEquals(0.50, loaded.typoRate, 0.0001)
        assertEquals(3000, loaded.wordBoundaryDelayMs)
        assertEquals(6.0, loaded.punctuationMultiplier, 0.0001)
        assertEquals(0.0, loaded.thinkingPauseProbability, 0.0001)
        assertEquals(0.90, loaded.burstVariation, 0.0001)
        assertEquals(4000, loaded.correctionPauseMinMs)
        assertEquals(4000, loaded.correctionPauseMaxMs)
    }

    @Test
    fun `preset matching derives matching preset or null for custom`() {
        val repo = SharedPrefsTypingSettingsRepository(context)
        assertEquals(TypingPreset.NORMAL, repo.settings.value.matchingPreset())

        repo.update(TypingPreset.SPEED_DEMON.settings)
        assertEquals(TypingPreset.SPEED_DEMON, repo.settings.value.matchingPreset())

        repo.update(TypingPreset.SPEED_DEMON.settings.copy(minWpm = 123))
        assertNull(repo.settings.value.matchingPreset())

        repo.resetToDefaults()
        assertEquals(TypingPreset.NORMAL, repo.settings.value.matchingPreset())
    }
}
