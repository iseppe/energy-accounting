package com.empathie.energyaccounting.ui

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import com.empathie.energyaccounting.domain.model.EnergyDimension
import com.empathie.energyaccounting.domain.model.FeelingStateSelection
import com.empathie.energyaccounting.domain.model.SystemDimensionKey
import com.empathie.energyaccounting.domain.model.TimeSlot
import com.empathie.energyaccounting.ui.daily.AddEditEntrySheet
import com.empathie.energyaccounting.ui.daily.EntryDraftState
import com.empathie.energyaccounting.ui.daily.visibleDimensions
import com.empathie.energyaccounting.ui.theme.EmpathieTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h1200dp")
class AddEditEntrySheetTest {

    @get:Rule
    val compose = createComposeRule()

    private val active = EnergyDimension(1L, "Physical", SystemDimensionKey.PHYSICAL, 0)
    private val archived = EnergyDimension(2L, "Focus", null, 1, isArchived = true)

    private fun setSheetContent(
        draft: EntryDraftState,
        onFeelingStateChange: (FeelingStateSelection?) -> Unit = {},
    ) {
        compose.setContent {
            EmpathieTheme {
                AddEditEntrySheet(
                    draft = draft,
                    templates = emptyList(),
                    dimensions = listOf(active),
                    hasUnsavedChanges = { false },
                    onDismiss = {},
                    onActivityChange = {},
                    onSituationalNoteChange = {},
                    onTimeSlotChange = {},
                    onDirectionChange = {},
                    onEnergyValueChange = {},
                    onSelectDimension = {},
                    onApplyTemplate = {},
                    onUpdateTemplateDefaultsChange = {},
                    onFeelingStateChange = onFeelingStateChange,
                    onSave = {},
                    onDelete = null,
                )
            }
        }
        compose.waitForIdle()
    }

    private fun defaultDraft(feelingState: FeelingStateSelection? = null) = EntryDraftState(
        timeSlot = TimeSlot.AFTERNOON,
        activity = "Quiet walk",
        selectedDimensionId = active.id,
        feelingState = feelingState,
    )

    /**
     * Robolectric does not inject touch events into ModalBottomSheet's dialog window, so
     * activate nodes through the same semantics OnClick action TalkBack uses.
     */
    private fun SemanticsNodeInteraction.clickSemantics() {
        performSemanticsAction(SemanticsActions.OnClick) { it() }
        compose.waitForIdle()
    }

    @Test
    fun `new entries hide archived dimensions`() {
        assertEquals(
            listOf(active),
            visibleDimensions(listOf(active, archived), selectedDimensionId = null),
        )
    }

    @Test
    fun `editing keeps the draft's archived dimension visible`() {
        assertEquals(
            listOf(active, archived),
            visibleDimensions(listOf(active, archived), selectedDimensionId = archived.id),
        )
    }

    @Test
    fun `empty feeling state shows the exploration prompt`() {
        setSheetContent(defaultDraft())

        compose.onNodeWithText("Feeling state (optional)").assertIsDisplayed()
        compose.onNodeWithText("Explore how this feels").assertIsDisplayed()
        compose.onNodeWithText("Plain-language phrases when words are hard").assertIsDisplayed()
        compose.onNodeWithContentDescription("Clear feeling state").assertDoesNotExist()
    }

    @Test
    fun `selected feeling state shows state phrase cue and inline clear`() {
        setSheetContent(
            defaultDraft(
                feelingState = FeelingStateSelection("overloaded", "fullhead", "foggy_slow"),
            )
        )

        compose.onNodeWithText("Overloaded · Head feels full").assertIsDisplayed()
        compose.onNodeWithText("Foggy · slow").assertIsDisplayed()
        compose.onNodeWithContentDescription("Clear feeling state").assertIsDisplayed()
        compose.onNodeWithText("Explore how this feels").assertDoesNotExist()
    }

    @Test
    fun `tapping inline clear invokes onFeelingStateChange with null without opening the picker`() {
        val changes = mutableListOf<FeelingStateSelection?>()
        setSheetContent(
            defaultDraft(
                feelingState = FeelingStateSelection("overloaded", "fullhead", "foggy_slow"),
            ),
            onFeelingStateChange = { changes += it },
        )

        compose.onNodeWithContentDescription("Clear feeling state").clickSemantics()

        assertEquals(listOf<FeelingStateSelection?>(null), changes)
        compose.onNodeWithText("How are you right now?").assertDoesNotExist()
    }

    @Test
    fun `tapping the feeling state card opens the picker and confirming reports the selection`() {
        val changes = mutableListOf<FeelingStateSelection?>()
        setSheetContent(defaultDraft(), onFeelingStateChange = { changes += it })

        compose.onNodeWithText("Explore how this feels").clickSemantics()
        compose.onNodeWithText("How are you right now?").assertIsDisplayed()

        compose.onNodeWithContentDescription("Overloaded, overwhelmed").clickSemantics()
        compose.onNodeWithText("Use", substring = true).clickSemantics()

        assertEquals(listOf<FeelingStateSelection?>(FeelingStateSelection("overloaded")), changes)
        compose.onNodeWithText("How are you right now?").assertDoesNotExist()
    }

    @Test
    fun `closing the picker discards edits and leaves the draft unchanged`() {
        val changes = mutableListOf<FeelingStateSelection?>()
        setSheetContent(defaultDraft(), onFeelingStateChange = { changes += it })

        compose.onNodeWithText("Explore how this feels").clickSemantics()
        compose.onNodeWithContentDescription("Overloaded, overwhelmed").clickSemantics()
        compose.onAllNodesWithContentDescription("Close").onLast().clickSemantics()

        assertEquals(emptyList<FeelingStateSelection?>(), changes)
        compose.onNodeWithText("How are you right now?").assertDoesNotExist()
        compose.onNodeWithText("Explore how this feels").assertIsDisplayed()
    }
}
