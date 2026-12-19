package com.empathie.energyaccounting.ui.common

import android.content.Context
import android.content.res.Configuration
import androidx.compose.ui.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.empathie.energyaccounting.domain.model.FeelingStateCatalog
import com.empathie.energyaccounting.domain.model.FeelingStateSelection
import com.empathie.energyaccounting.ui.theme.EmpathieColors
import com.empathie.energyaccounting.ui.theme.FeelingStateColorsDark
import com.empathie.energyaccounting.ui.theme.FeelingStateColorsLight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
class FeelingStateLabelsTest {

    private val baseContext: Context
        get() = ApplicationProvider.getApplicationContext()

    private fun localizedContext(locale: Locale): Context {
        val config = Configuration(baseContext.resources.configuration).apply { setLocale(locale) }
        return baseContext.createConfigurationContext(config)
    }

    private fun enContext(): Context = localizedContext(Locale.ENGLISH)

    private fun itContext(): Context = localizedContext(Locale.ITALIAN)

    @Test
    fun `formatFeelingStateCompact keeps state and optional phrase only`() {
        val context = enContext()

        assertEquals(
            "Overloaded",
            formatFeelingStateCompact(context, FeelingStateSelection("overloaded")),
        )
        assertEquals(
            "Overloaded · Head feels full",
            formatFeelingStateCompact(
                context,
                FeelingStateSelection("overloaded", "fullhead"),
            ),
        )
        assertEquals(
            "Overloaded · Head feels full",
            formatFeelingStateCompact(
                context,
                FeelingStateSelection("overloaded", "fullhead", "foggy_slow"),
            ),
        )
    }

    @Test
    fun `formatFeelingStateFull joins every present level in en and it`() {
        val selection = FeelingStateSelection("overloaded", "fullhead", "foggy_slow")

        assertEquals(
            "Overloaded · Head feels full · Foggy · slow",
            formatFeelingStateFull(enContext(), selection),
        )
        assertEquals(
            "Sovraccarico · Testa troppo piena · Nebbia · lento",
            formatFeelingStateFull(itContext(), selection),
        )
        assertEquals(
            "Overloaded",
            formatFeelingStateFull(enContext(), FeelingStateSelection("overloaded")),
        )
        assertEquals(
            "Overloaded · Head feels full",
            formatFeelingStateFull(
                enContext(),
                FeelingStateSelection("overloaded", "fullhead"),
            ),
        )
    }

    @Test
    fun `label helpers resolve localized state emotion phrase and cue strings`() {
        val en = enContext()
        val it = itContext()

        assertEquals("Overloaded", feelingStateName(en, "overloaded"))
        assertEquals("Sovraccarico", feelingStateName(it, "overloaded"))
        assertEquals("overwhelmed", feelingEmotionSubtitle(en, "overloaded"))
        assertEquals("sopraffatto", feelingEmotionSubtitle(it, "overloaded"))
        assertEquals("Head feels full", feelingPhraseLabel(en, "overloaded", "fullhead"))
        assertEquals("Testa troppo piena", feelingPhraseLabel(it, "overloaded", "fullhead"))
        assertEquals(
            "Foggy · slow",
            feelingCueLabel(en, "overloaded", "fullhead", "foggy_slow"),
        )
        assertEquals(
            "Nebbia · lento",
            feelingCueLabel(it, "overloaded", "fullhead", "foggy_slow"),
        )
    }

    @Test
    fun `buildFeelingStateLabelMap maps every canonical segment path`() {
        val labels = buildFeelingStateLabelMap(enContext())

        assertEquals(12 + 60 + 120, labels.size)
        assertEquals("Overloaded", labels["overloaded"])
        assertEquals("Head feels full", labels["overloaded/fullhead"])
        assertEquals("Foggy · slow", labels["overloaded/fullhead/foggy_slow"])
        assertEquals("Regulated", labels["regulated"])
        assertEquals("Calm · present", labels["regulated/steady/calm_present"])
    }

    @Test
    fun `searchFeelingPhrases matches diacritic insensitive italian phrases`() {
        val context = itContext()

        val piuMatches = searchFeelingPhrases(context, "piu")
        assertTrue(
            "Expected 'piu' to match Senza più tempo",
            piuMatches.any { it.state.id == "overloaded" && it.phrase.id == "notime" },
        )

        val unfairMatches = searchFeelingPhrases(context, "e profondamente")
        assertTrue(
            "Expected 'e profondamente' to match È profondamente ingiusto",
            unfairMatches.any {
                it.state.id == "dysregulated" && it.phrase.id == "unfair"
            },
        )
    }

    @Test
    fun `searchFeelingPhrases normalizes straight and curly apostrophes`() {
        val context = enContext()

        val straight = searchFeelingPhrases(context, "can't")
        val curly = searchFeelingPhrases(context, "can’t")

        assertTrue(
            "Expected \"can't\" to match Can't switch off",
            straight.any { it.state.id == "overloaded" && it.phrase.id == "switchoff" },
        )
        assertEquals(straight, curly)
    }

    @Test
    fun `searchFeelingPhrases matches cue text as well as phrases`() {
        val context = enContext()

        val matches = searchFeelingPhrases(context, "foggy")

        assertTrue(
            "Expected 'foggy' cue text to match overloaded/fullhead",
            matches.any { it.state.id == "overloaded" && it.phrase.id == "fullhead" },
        )
        assertTrue(
            "Expected blank query to return no matches",
            searchFeelingPhrases(context, "   ").isEmpty(),
        )
    }

    @Test
    fun `feelingStateColor resolves catalog colors and falls back to muted surface for unknown ids`() {
        val colors = EmpathieColors(
            gain = Color.Unspecified,
            spend = Color.Unspecified,
            net = Color.Unspecified,
            surfaceRaised = Color.Unspecified,
            surfaceSunken = Color.Unspecified,
            border = Color.Unspecified,
            onSurfaceMuted = Color(0xFF626875),
            dimensionColors = emptyList(),
            feelingStateColors = FeelingStateColorsLight,
            isDark = false,
        )

        assertEquals(
            FeelingStateColorsLight.getValue("overloaded"),
            feelingStateColor(colors, "overloaded"),
        )
        assertEquals(colors.onSurfaceMuted, feelingStateColor(colors, "unknown_state"))
    }

    @Test
    fun `feeling state palettes cover all 12 catalog states with exact spec colors`() {
        val expectedLight = mapOf(
            "regulated" to Color(0xFF5D917B),
            "activated" to Color(0xFFC49A3A),
            "overloaded" to Color(0xFFCC7E47),
            "dysregulated" to Color(0xFFB85A4A),
            "shutdown" to Color(0xFF5B82A6),
            "disconnected" to Color(0xFF6B8FA3),
            "alert" to Color(0xFFA3727A),
            "scattered" to Color(0xFFA88B5A),
            "masking" to Color(0xFF7E77A6),
            "frozen" to Color(0xFF54858A),
            "fawning" to Color(0xFF9B8370),
            "shame" to Color(0xFF8F5E72),
        )
        val expectedDark = mapOf(
            "regulated" to Color(0xFF5EC2A6),
            "activated" to Color(0xFFE0BA60),
            "overloaded" to Color(0xFFE29B61),
            "dysregulated" to Color(0xFFD97C6C),
            "shutdown" to Color(0xFF7DA6CC),
            "disconnected" to Color(0xFF8FB3C7),
            "alert" to Color(0xFFC4929A),
            "scattered" to Color(0xFFC9AC7A),
            "masking" to Color(0xFFA29BCC),
            "frozen" to Color(0xFF76A8AD),
            "fawning" to Color(0xFFBDA490),
            "shame" to Color(0xFFB58296),
        )

        val ids = FeelingStateCatalog.states.map { it.id }.toSet()
        assertEquals("Expected all 12 states", 12, ids.size)
        assertTrue(
            "Light palette missing states: ${ids - FeelingStateColorsLight.keys}",
            FeelingStateColorsLight.keys.containsAll(ids),
        )
        assertTrue(
            "Dark palette missing states: ${ids - FeelingStateColorsDark.keys}",
            FeelingStateColorsDark.keys.containsAll(ids),
        )
        assertEquals(expectedLight, FeelingStateColorsLight)
        assertEquals(expectedDark, FeelingStateColorsDark)
    }
}
