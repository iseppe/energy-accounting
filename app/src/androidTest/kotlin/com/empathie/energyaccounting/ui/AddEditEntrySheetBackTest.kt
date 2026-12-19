package com.empathie.energyaccounting.ui

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.lifecycle.viewModelScope
import com.empathie.energyaccounting.R
import com.empathie.energyaccounting.data.local.EnergyAccountingDatabase
import com.empathie.energyaccounting.data.repository.EnergyAccountingRepository
import com.empathie.energyaccounting.domain.model.TimeSlot
import com.empathie.energyaccounting.ui.daily.DailyAccountScreen
import com.empathie.energyaccounting.ui.daily.DailyAccountViewModel
import com.empathie.energyaccounting.ui.theme.EmpathieTheme
import com.empathie.energyaccounting.ui.theme.ThemeMode
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@RunWith(AndroidJUnit4::class)
class AddEditEntrySheetBackTest {
    @get:Rule val compose = createComposeRule()
    private lateinit var context: Context
    private lateinit var db: EnergyAccountingDatabase
    private lateinit var repo: EnergyAccountingRepository
    private lateinit var viewModel: DailyAccountViewModel
    private var showScreen by mutableStateOf(true)

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        assertEquals("com.empathie.energyaccounting.uitest", context.packageName)
        db = Room.inMemoryDatabaseBuilder(context, EnergyAccountingDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = EnergyAccountingRepository(db)
        runBlocking { db.ensureSeeded() }
        viewModel = DailyAccountViewModel(
            repo,
            Clock.fixed(Instant.parse("2026-11-12T12:00:00Z"), ZoneOffset.UTC),
        )
        compose.setContent {
            if (showScreen) EmpathieTheme(ThemeMode.LIGHT) { DailyAccountScreen(viewModel) }
        }
    }

    @After
    fun tearDown() {
        compose.runOnIdle { showScreen = false }
        compose.waitForIdle()
        runBlocking {
            viewModel.viewModelScope.coroutineContext[Job]?.cancelAndJoin()
            db.withTransaction { }
        }
        db.close()
    }

    @Test
    fun backWithUnsavedDraftShowsPromptAndKeepsSheetUsable() {
        lateinit var sheetTitle: String
        compose.runOnIdle {
            sheetTitle = context.getString(
                R.string.add_entry_for_slot,
                context.getString(R.string.time_slot_afternoon),
            )
            viewModel.openNewEntrySheet(TimeSlot.AFTERNOON)
        }
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText(sheetTitle).fetchSemanticsNodes().isNotEmpty()
        }
        compose.runOnIdle { viewModel.onActivityChange("prova") }
        compose.waitForIdle()

        Espresso.pressBack()

        compose.waitUntil(5_000) {
            compose.onAllNodesWithText(context.getString(R.string.discard_changes_title))
                .fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText(sheetTitle).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.keep_editing)).performClick()
        compose.waitForIdle()

        assertNotNull(viewModel.draftState.value)
        assertEquals("prova", viewModel.draftState.value?.activity)
        compose.onNodeWithText(sheetTitle).assertIsDisplayed()
        compose.onNodeWithText("prova").assertIsDisplayed()
        compose.onNodeWithContentDescription(context.getString(R.string.close)).assertIsDisplayed()

        Espresso.pressBack()
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText(context.getString(R.string.discard_changes_title))
                .fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText(context.getString(R.string.discard_changes)).performClick()
        compose.waitUntil(5_000) { viewModel.draftState.value == null }
        compose.waitForIdle()
        compose.onNodeWithText(sheetTitle).assertDoesNotExist()
    }

    @Test
    fun backOnCleanDraftClosesWithoutPrompt() {
        lateinit var sheetTitle: String
        compose.runOnIdle {
            sheetTitle = context.getString(
                R.string.add_entry_for_slot,
                context.getString(R.string.time_slot_afternoon),
            )
            viewModel.openNewEntrySheet(TimeSlot.AFTERNOON)
        }
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText(sheetTitle).fetchSemanticsNodes().isNotEmpty()
        }

        Espresso.pressBack()

        compose.waitUntil(5_000) { viewModel.draftState.value == null }
        compose.waitForIdle()
        assertNull(viewModel.draftState.value)
        compose.onNodeWithText(sheetTitle).assertDoesNotExist()
        compose.onNodeWithText(context.getString(R.string.discard_changes_title)).assertDoesNotExist()
    }
}
