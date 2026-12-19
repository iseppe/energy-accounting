package com.empathie.energyaccounting.ui.daily

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import com.empathie.energyaccounting.domain.model.FeelingStateCatalog
import com.empathie.energyaccounting.domain.model.FeelingStateSelection
import com.empathie.energyaccounting.ui.theme.EmpathieTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h1200dp")
class FeelingStatePickerSheetTest {

    @get:Rule
    val compose = createComposeRule()

    private val confirmCalls = mutableListOf<FeelingStateSelection?>()
    private var dismissCalls = 0

    private fun openSheet(initialSelection: FeelingStateSelection? = null) {
        compose.setContent {
            EmpathieTheme {
                FeelingStatePickerSheet(
                    initialSelection = initialSelection,
                    onConfirm = { confirmCalls += it },
                    onDismiss = { dismissCalls += 1 },
                )
            }
        }
        compose.waitForIdle()
    }

    /**
     * Robolectric does not inject touch events into ModalBottomSheet's dialog window, so
     * activate nodes through the same semantics OnClick action TalkBack uses.
     */
    private fun SemanticsNodeInteraction.clickSemantics() {
        performSemanticsAction(SemanticsActions.OnClick) { it() }
        compose.waitForIdle()
    }

    private fun selectListMode() {
        compose.onNodeWithText("List & Search").clickSemantics()
    }

    private fun clickUse() {
        compose.onNodeWithText("Use", substring = true).clickSemantics()
    }

    private fun selectOverloadedDepth2InListMode() {
        selectListMode()
        compose.onNodeWithText("Overloaded").clickSemantics()
        compose.onNodeWithText("Head feels full").clickSemantics()
    }

    @Test
    fun `hit test wheel segment rejects inner and outer radii`() {
        assertNull(hitTestWheelSegment(dx = 0f, dy = 0f, innerRadius = 40f, outerRadius = 100f, segmentCount = 12))
        assertNull(hitTestWheelSegment(dx = 0f, dy = 20f, innerRadius = 40f, outerRadius = 100f, segmentCount = 12))
        assertNull(hitTestWheelSegment(dx = 0f, dy = 120f, innerRadius = 40f, outerRadius = 100f, segmentCount = 12))
    }

    @Test
    fun `hit test wheel segment maps clockwise from twelve o'clock`() {
        assertEquals(0, hitTestWheelSegment(dx = 5f, dy = -70f, innerRadius = 40f, outerRadius = 100f, segmentCount = 12))
        assertEquals(3, hitTestWheelSegment(dx = 70f, dy = 5f, innerRadius = 40f, outerRadius = 100f, segmentCount = 12))
        assertEquals(6, hitTestWheelSegment(dx = -5f, dy = 70f, innerRadius = 40f, outerRadius = 100f, segmentCount = 12))
        assertEquals(9, hitTestWheelSegment(dx = -70f, dy = -5f, innerRadius = 40f, outerRadius = 100f, segmentCount = 12))
    }

    @Test
    fun `wheel label rotation keeps all 12 segment labels upright`() {
        val sweep = 360f / 12
        (0 until 12).forEach { index ->
            val angleDegrees = -90f + (index + 0.5f) * sweep
            val rotation = wheelLabelRotation(angleDegrees)
            assertTrue(
                "segment $index rotation $rotation should be normalized to [0, 360)",
                rotation >= 0f && rotation < 360f,
            )
            val signed = if (rotation > 180f) rotation - 360f else rotation
            assertTrue(
                "segment $index at $angleDegrees produced upside-down rotation $rotation",
                abs(signed) <= 90f + 0.001f,
            )
        }
    }

    @Test
    fun `wheel accessible state target selects depth 1 and Use confirms`() {
        openSheet()

        compose.onNodeWithContentDescription("Overloaded, overwhelmed")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
            .clickSemantics()
        clickUse()

        assertEquals(listOf<FeelingStateSelection?>(FeelingStateSelection("overloaded")), confirmCalls)
    }

    @Test
    fun `stopping at depth 1 in list mode confirms state selection`() {
        openSheet()
        selectListMode()

        compose.onNodeWithText("Overloaded").clickSemantics()
        clickUse()

        assertEquals(listOf<FeelingStateSelection?>(FeelingStateSelection("overloaded")), confirmCalls)
    }

    @Test
    fun `stopping at depth 2 confirms state and phrase selection`() {
        openSheet()

        selectOverloadedDepth2InListMode()
        clickUse()

        assertEquals(
            listOf<FeelingStateSelection?>(FeelingStateSelection("overloaded", "fullhead")),
            confirmCalls,
        )
    }

    @Test
    fun `toggling a cue confirms depth 3 selection`() {
        openSheet()

        selectOverloadedDepth2InListMode()
        compose.onNodeWithText("Foggy · slow").clickSemantics()
        clickUse()

        assertEquals(
            listOf<FeelingStateSelection?>(
                FeelingStateSelection("overloaded", "fullhead", "foggy_slow"),
            ),
            confirmCalls,
        )
    }

    @Test
    fun `tapping the active phrase again collapses back to depth 1`() {
        openSheet()

        selectOverloadedDepth2InListMode()
        compose.onNodeWithText("Foggy · slow").clickSemantics()
        compose.onNodeWithText("Foggy · slow").assertIsDisplayed()

        compose.onNodeWithText("Head feels full").clickSemantics()
        compose.onNodeWithText("Foggy · slow").assertDoesNotExist()

        clickUse()
        assertEquals(listOf<FeelingStateSelection?>(FeelingStateSelection("overloaded")), confirmCalls)
    }

    @Test
    fun `Not sure shortcut selects disconnected dunno and Use confirms`() {
        openSheet()

        compose.onNodeWithText("Not sure").clickSemantics()
        clickUse()

        assertEquals(
            listOf<FeelingStateSelection?>(FeelingStateCatalog.NOT_SURE_SELECTION),
            confirmCalls,
        )
    }

    @Test
    fun `toggling the active cue again collapses back to depth 2`() {
        openSheet()

        selectOverloadedDepth2InListMode()
        compose.onNodeWithText("Foggy · slow").clickSemantics()
        compose.onNodeWithText("Foggy · slow").clickSemantics()
        compose.onNodeWithText("Stuck · nothing clicks").assertIsDisplayed()

        clickUse()
        assertEquals(
            listOf<FeelingStateSelection?>(FeelingStateSelection("overloaded", "fullhead")),
            confirmCalls,
        )
    }

    @Test
    fun `Clear is disabled when opened with no selection`() {
        openSheet()

        compose.onNodeWithText("Clear").assertIsNotEnabled()
    }

    @Test
    fun `selecting a search result from default wheel mode switches to list and shows cues`() {
        openSheet()

        compose.onNodeWithText("Search phrases").performTextInput("noise")
        compose.waitForIdle()
        compose.onNodeWithText("Too much noise or light").clickSemantics()

        compose.onNodeWithText("All states").assertIsDisplayed()
        compose.onNodeWithText("On edge · prickly").assertIsDisplayed()
        compose.onNodeWithText("Hurts · need to leave").assertIsDisplayed()
        compose.onNodeWithText("noise").assertDoesNotExist()
    }

    @Test
    fun `search filters phrases across states and selecting a result shows its cues`() {
        openSheet()
        selectListMode()

        compose.onNodeWithText("Search phrases").performTextInput("noise")
        compose.waitForIdle()

        compose.onNodeWithText("Too much noise or light").assertIsDisplayed()
        compose.onNodeWithText("Overloaded").assertIsDisplayed()

        compose.onNodeWithText("Too much noise or light").clickSemantics()

        compose.onNodeWithText("On edge · prickly").assertIsDisplayed()
        compose.onNodeWithText("Hurts · need to leave").assertIsDisplayed()
        compose.onNodeWithText("noise").assertDoesNotExist()
    }

    @Test
    fun `Clear immediately confirms null when opened with an existing selection`() {
        openSheet(initialSelection = FeelingStateSelection("overloaded", "fullhead"))

        compose.onNodeWithText("Clear").clickSemantics()

        assertEquals(listOf<FeelingStateSelection?>(null), confirmCalls)
        assertEquals(0, dismissCalls)
    }

    @Test
    fun `Close discards picker edits and calls onDismiss without confirming`() {
        openSheet(initialSelection = FeelingStateSelection("regulated"))
        selectListMode()

        compose.onNodeWithText("All states").clickSemantics()
        compose.onNodeWithText("Overloaded").clickSemantics()

        compose.onNodeWithContentDescription("Close").clickSemantics()

        assertEquals(0, confirmCalls.size)
        assertEquals(1, dismissCalls)
    }

    @Test
    fun `switching between wheel and list keeps the sheet header and footer anchored`() {
        openSheet()
        val titleBefore = compose.onNodeWithText("How are you right now?")
            .fetchSemanticsNode().boundsInRoot.top
        val footerBefore = compose.onNodeWithText("Use", substring = true)
            .fetchSemanticsNode().boundsInRoot.top

        selectListMode()

        val titleAfter = compose.onNodeWithText("How are you right now?")
            .fetchSemanticsNode().boundsInRoot.top
        val footerAfter = compose.onNodeWithText("Use", substring = true)
            .fetchSemanticsNode().boundsInRoot.top
        assertEquals("Sheet title moved when switching to List & Search", titleBefore, titleAfter, 0.5f)
        assertEquals("Sheet footer moved when switching to List & Search", footerBefore, footerAfter, 0.5f)
    }

    @Test
    fun `search field stays a compact single-line height`() {
        openSheet()
        val fieldHeightDp = compose.onNode(hasSetTextAction())
            .fetchSemanticsNode().boundsInRoot.height / compose.density.density
        // Robolectric's text metrics make a single-line M3 field measure 68dp (56dp on device);
        // a two-line wrapped placeholder measured 80dp+.
        assertTrue("Search field height $fieldHeightDp dp should stay compact", fieldHeightDp <= 72f)
    }
}
