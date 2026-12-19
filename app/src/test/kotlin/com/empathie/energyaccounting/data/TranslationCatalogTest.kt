package com.empathie.energyaccounting.data

import android.content.Context
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import com.empathie.energyaccounting.R
import com.empathie.energyaccounting.data.export.PdfLabels
import com.empathie.energyaccounting.domain.model.FeelingStateCatalog
import com.empathie.energyaccounting.ui.common.buildFeelingStateLabelMap
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
class TranslationCatalogTest {

    @Test
    fun `translations_json asset contains non-blank en and it strings for every key and generates valid Android resources`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val rawJson = context.assets.open("translations.json").bufferedReader().use { it.readText() }
        val root = Json.parseToJsonElement(rawJson).jsonObject
        assertTrue("Expected at least 85 translation keys", root.size >= 85)

        root.forEach { (key, element) ->
            val obj = element.jsonObject
            val en = obj["en"]?.jsonPrimitive?.content
            val it = obj["it"]?.jsonPrimitive?.content
            assertFalse("Missing 'en' for key '$key'", en.isNullOrBlank())
            assertFalse("Missing 'it' for key '$key'", it.isNullOrBlank())
        }

        val enConfig = Configuration(context.resources.configuration).apply { setLocale(Locale.ENGLISH) }
        val itConfig = Configuration(context.resources.configuration).apply { setLocale(Locale.ITALIAN) }
        val enCtx = context.createConfigurationContext(enConfig)
        val itCtx = context.createConfigurationContext(itConfig)

        assertEquals("Manage & Export", enCtx.getString(R.string.tab_manage))
        assertEquals(
            "Update default template for \"sveglia\"",
            enCtx.getString(R.string.update_default_template, "sveglia"),
        )
        assertTrue(itCtx.getString(R.string.reminder_permission_rationale).contains("all'app"))
        assertEquals("Condividi PDF", itCtx.getString(R.string.share_pdf))
    }

    @Test
    fun `feeling state catalog keys exist in translations_json and resolve in en and it resources`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val rawJson = context.assets.open("translations.json").bufferedReader().use { it.readText() }
        val root = Json.parseToJsonElement(rawJson).jsonObject

        val enConfig = Configuration(context.resources.configuration).apply { setLocale(Locale.ENGLISH) }
        val itConfig = Configuration(context.resources.configuration).apply { setLocale(Locale.ITALIAN) }
        val enCtx = context.createConfigurationContext(enConfig)
        val itCtx = context.createConfigurationContext(itConfig)

        val catalogKeys = buildList {
            FeelingStateCatalog.states.forEach { state ->
                add(state.nameKey)
                add(state.emotionKey)
                state.phrases.forEach { phrase ->
                    add(phrase.labelKey)
                    phrase.cues.forEach { cue -> add(cue.labelKey) }
                }
            }
        }
        assertEquals("Expected 12 state + 12 emotion + 60 phrase + 120 cue keys", 204, catalogKeys.size)
        assertEquals("Catalog keys must be unique", 204, catalogKeys.toSet().size)

        catalogKeys.forEach { key ->
            val obj = root[key]?.jsonObject
            assertNotNull("Missing translation entry for '$key'", obj)
            val en = obj!!["en"]?.jsonPrimitive?.content
            val it = obj["it"]?.jsonPrimitive?.content
            assertFalse("Missing 'en' for feeling catalog key '$key'", en.isNullOrBlank())
            assertFalse("Missing 'it' for feeling catalog key '$key'", it.isNullOrBlank())

            val enId = enCtx.resources.getIdentifier(key, "string", enCtx.packageName)
            val itId = itCtx.resources.getIdentifier(key, "string", itCtx.packageName)
            assertNotEquals("Missing EN string resource for '$key'", 0, enId)
            assertNotEquals("Missing IT string resource for '$key'", 0, itId)
            assertEquals("EN resource mismatch for '$key'", en, enCtx.getString(enId))
            assertEquals("IT resource mismatch for '$key'", it, itCtx.getString(itId))
        }

        assertEquals("Overloaded", enCtx.getString(R.string.feeling_state_overloaded))
        assertEquals("Sovraccarico", itCtx.getString(R.string.feeling_state_overloaded))
        assertEquals("Head feels full", enCtx.getString(R.string.feeling_phrase_overloaded_fullhead))
        assertEquals("Testa troppo piena", itCtx.getString(R.string.feeling_phrase_overloaded_fullhead))
        assertEquals("Foggy · slow", enCtx.getString(R.string.feeling_cue_overloaded_fullhead_foggy_slow))
        assertEquals("Nebbia · lento", itCtx.getString(R.string.feeling_cue_overloaded_fullhead_foggy_slow))
    }

    @Test
    fun `pdf english feeling state defaults stay in parity with translations_json resources`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val enConfig = Configuration(context.resources.configuration).apply { setLocale(Locale.ENGLISH) }
        val enCtx = context.createConfigurationContext(enConfig)

        val fromResources = PdfLabels.from(enCtx)
        val expectedLabels = buildFeelingStateLabelMap(enCtx)

        assertEquals(expectedLabels, fromResources.feelingStateLabels)
        assertEquals(fromResources.feelingStateLabels, PdfLabels.english.feelingStateLabels)
        assertEquals(fromResources.feelingStatePrefix, PdfLabels.english.feelingStatePrefix)
        assertEquals(fromResources.frequentStates, PdfLabels.english.frequentStates)
    }

    @Test
    fun `feeling state UI copy keys exist in translations_json and resolve in en and it resources`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val rawJson = context.assets.open("translations.json").bufferedReader().use { it.readText() }
        val root = Json.parseToJsonElement(rawJson).jsonObject

        val enConfig = Configuration(context.resources.configuration).apply { setLocale(Locale.ENGLISH) }
        val itConfig = Configuration(context.resources.configuration).apply { setLocale(Locale.ITALIAN) }
        val enCtx = context.createConfigurationContext(enConfig)
        val itCtx = context.createConfigurationContext(itConfig)

        val uiKeys = listOf(
            "feeling_state_section",
            "feeling_state_empty_title",
            "feeling_state_empty_subtitle",
            "feeling_state_picker_title",
            "feeling_state_mode_wheel",
            "feeling_state_mode_list",
            "feeling_state_search_placeholder",
            "feeling_state_not_sure",
            "feeling_state_wheel_center_top",
            "feeling_state_wheel_center_bottom",
            "feeling_state_step2_hint",
            "feeling_state_all_states",
            "feeling_state_clear",
            "feeling_state_use_prefix",
            "feeling_state_use_empty",
            "feeling_state_no_results",
            "clear_feeling_state",
            "insights_frequent_states",
            "insights_states_tagged_subtitle",
            "pdf_feeling_state_prefix",
            "pdf_frequent_states",
        )

        uiKeys.forEach { key ->
            val obj = root[key]?.jsonObject
            assertNotNull("Missing translation entry for '$key'", obj)
            assertFalse(
                "Missing 'en' for UI key '$key'",
                obj!!["en"]?.jsonPrimitive?.content.isNullOrBlank(),
            )
            assertFalse(
                "Missing 'it' for UI key '$key'",
                obj["it"]?.jsonPrimitive?.content.isNullOrBlank(),
            )
            val enId = enCtx.resources.getIdentifier(key, "string", enCtx.packageName)
            val itId = itCtx.resources.getIdentifier(key, "string", itCtx.packageName)
            assertNotEquals("Missing EN string resource for '$key'", 0, enId)
            assertNotEquals("Missing IT string resource for '$key'", 0, itId)
            assertFalse("Blank EN resource for '$key'", enCtx.getString(enId).isBlank())
            assertFalse("Blank IT resource for '$key'", itCtx.getString(itId).isBlank())
        }
    }
}
