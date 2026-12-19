package com.empathie.energyaccounting.domain

import com.empathie.energyaccounting.domain.model.FeelingStateCatalog
import com.empathie.energyaccounting.domain.model.FeelingStateSelection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class FeelingStateCatalogTest {

    @Test
    fun `catalog has 12 unique states in wheel order with 5 phrases and 2 cues each`() {
        val expectedStateIds = listOf(
            "regulated",
            "activated",
            "overloaded",
            "dysregulated",
            "shutdown",
            "disconnected",
            "alert",
            "scattered",
            "masking",
            "frozen",
            "fawning",
            "shame",
        )
        val states = FeelingStateCatalog.states

        assertEquals(expectedStateIds, states.map { it.id })
        assertEquals(12, states.size)
        assertEquals(12, states.map { it.id }.toSet().size)

        states.forEach { state ->
            assertEquals("feeling_state_${state.id}", state.nameKey)
            assertEquals("feeling_emo_${state.id}", state.emotionKey)
            assertEquals(5, state.phrases.size)
            assertEquals(5, state.phrases.map { it.id }.toSet().size)
            state.phrases.forEach { phrase ->
                assertEquals("feeling_phrase_${state.id}_${phrase.id}", phrase.labelKey)
                assertEquals(2, phrase.cues.size)
                assertEquals(2, phrase.cues.map { it.id }.toSet().size)
                phrase.cues.forEach { cue ->
                    assertEquals(
                        "feeling_cue_${state.id}_${phrase.id}_${cue.id}",
                        cue.labelKey,
                    )
                }
            }
        }

        assertEquals(60, states.sumOf { it.phrases.size })
        assertEquals(120, states.sumOf { it.phrases.sumOf { phrase -> phrase.cues.size } })
        assertEquals(
            FeelingStateSelection("disconnected", "dunno"),
            FeelingStateCatalog.NOT_SURE_SELECTION,
        )
    }

    @Test
    fun `catalog lookups resolve states phrases and cues`() {
        val state = FeelingStateCatalog.findState("overloaded")
        assertEquals("overloaded", state?.id)
        assertNull(FeelingStateCatalog.findState("unknown"))

        val phrase = FeelingStateCatalog.findPhrase("overloaded", "fullhead")
        assertEquals("fullhead", phrase?.id)
        assertNull(FeelingStateCatalog.findPhrase("overloaded", "dunno"))

        val cue = FeelingStateCatalog.findCue("overloaded", "fullhead", "foggy_slow")
        assertEquals("foggy_slow", cue?.id)
        assertNull(FeelingStateCatalog.findCue("overloaded", "fullhead", "unknown"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `selection rejects blank stateId`() {
        FeelingStateSelection("  ")
    }

    @Test(expected = IllegalArgumentException::class)
    fun `selection rejects cueId when phraseId is null`() {
        FeelingStateSelection("overloaded", phraseId = null, cueId = "foggy_slow")
    }

    @Test
    fun `toStorageKey and parsers round-trip depth 1 2 and 3`() {
        assertRoundTrip(FeelingStateSelection("overloaded"), "overloaded")
        assertRoundTrip(
            FeelingStateSelection("overloaded", "fullhead"),
            "overloaded/fullhead",
        )
        assertRoundTrip(
            FeelingStateSelection("overloaded", "fullhead", "foggy_slow"),
            "overloaded/fullhead/foggy_slow",
        )
    }

    @Test
    fun `parseOrNull returns null for null blank unknown and mismatched parents`() {
        assertNull(FeelingStateCatalog.parseOrNull(null))
        assertNull(FeelingStateCatalog.parseOrNull("  "))
        assertNull(FeelingStateCatalog.parseOrNull("unknown/x"))
        assertNull(FeelingStateCatalog.parseOrNull("overloaded/dunno"))
    }

    @Test
    fun `parseStrict throws on malformed or unknown IDs`() {
        listOf(
            "a/b/c/d",
            "overloaded/",
            "/overloaded",
            "unknown",
            "unknown/x",
            "overloaded/dunno",
            "overloaded/unknown",
            "overloaded/fullhead/unknown",
            "overloaded//foggy_slow",
        ).forEach { raw ->
            assertThrows(IllegalArgumentException::class.java) {
                FeelingStateCatalog.parseStrict(raw)
            }
        }
    }

    @Test
    fun `alias resolves legacy storage key to canonical selection`() {
        assertEquals(
            FeelingStateSelection("overloaded", "fullhead"),
            FeelingStateCatalog.parseStrict(
                "legacy_state/old_phrase",
                aliases = mapOf("legacy_state/old_phrase" to "overloaded/fullhead"),
            ),
        )
    }

    @Test
    fun `visibleStates hides retired states unless selected`() {
        val retiredStates = FeelingStateCatalog.states.map { state ->
            if (state.id == "overloaded") state.copy(isRetired = true) else state
        }

        val visibleWithoutSelection = FeelingStateCatalog.visibleStates(null, retiredStates)
        assertEquals(11, visibleWithoutSelection.size)
        assertFalse(visibleWithoutSelection.any { it.id == "overloaded" })

        val visibleWithSelection = FeelingStateCatalog.visibleStates("overloaded", retiredStates)
        assertEquals(12, visibleWithSelection.size)
        assertTrue(visibleWithSelection.any { it.id == "overloaded" })
    }

    @Test
    fun `visiblePhrases hides retired phrases unless selected`() {
        val state = FeelingStateCatalog.findState("overloaded")!!
        val stateWithRetiredPhrase = state.copy(
            phrases = state.phrases.map { phrase ->
                if (phrase.id == "fullhead") phrase.copy(isRetired = true) else phrase
            },
        )

        val visibleWithoutSelection = FeelingStateCatalog.visiblePhrases(stateWithRetiredPhrase, null)
        assertEquals(4, visibleWithoutSelection.size)
        assertFalse(visibleWithoutSelection.any { it.id == "fullhead" })

        val visibleWithSelection =
            FeelingStateCatalog.visiblePhrases(stateWithRetiredPhrase, "fullhead")
        assertEquals(5, visibleWithSelection.size)
        assertTrue(visibleWithSelection.any { it.id == "fullhead" })
    }

    @Test
    fun `visibleCues hides retired cues unless selected`() {
        val phrase = FeelingStateCatalog.findPhrase("overloaded", "fullhead")!!
        val phraseWithRetiredCue = phrase.copy(
            cues = phrase.cues.map { cue ->
                if (cue.id == "foggy_slow") cue.copy(isRetired = true) else cue
            },
        )

        val visibleWithoutSelection = FeelingStateCatalog.visibleCues(phraseWithRetiredCue, null)
        assertEquals(1, visibleWithoutSelection.size)
        assertFalse(visibleWithoutSelection.any { it.id == "foggy_slow" })

        val visibleWithSelection = FeelingStateCatalog.visibleCues(phraseWithRetiredCue, "foggy_slow")
        assertEquals(2, visibleWithSelection.size)
        assertTrue(visibleWithSelection.any { it.id == "foggy_slow" })
    }

    @Test
    fun `parseStrict accepts every catalog path including phrases and cues`() {
        assertTrue(FeelingStateCatalog.states.none { it.isRetired })
        FeelingStateCatalog.states.forEach { state ->
            assertEquals(
                FeelingStateSelection(state.id),
                FeelingStateCatalog.parseStrict(state.id),
            )
            state.phrases.forEach { phrase ->
                assertEquals(
                    FeelingStateSelection(state.id, phrase.id),
                    FeelingStateCatalog.parseStrict("${state.id}/${phrase.id}"),
                )
                phrase.cues.forEach { cue ->
                    assertEquals(
                        FeelingStateSelection(state.id, phrase.id, cue.id),
                        FeelingStateCatalog.parseStrict("${state.id}/${phrase.id}/${cue.id}"),
                    )
                }
            }
        }
    }

    private fun assertRoundTrip(selection: FeelingStateSelection, expectedKey: String) {
        assertEquals(expectedKey, selection.toStorageKey())
        assertEquals(selection, FeelingStateCatalog.parseStrict(expectedKey))
        assertEquals(selection, FeelingStateCatalog.parseOrNull(expectedKey))
    }
}
