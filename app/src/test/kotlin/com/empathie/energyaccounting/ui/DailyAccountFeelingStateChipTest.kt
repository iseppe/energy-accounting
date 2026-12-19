package com.empathie.energyaccounting.ui

import android.content.Context
import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import com.empathie.energyaccounting.data.local.EnergyAccountingDatabase
import com.empathie.energyaccounting.data.repository.EnergyAccountingRepository
import com.empathie.energyaccounting.domain.model.Direction
import com.empathie.energyaccounting.domain.model.Entry
import com.empathie.energyaccounting.domain.model.FeelingStateCatalog
import com.empathie.energyaccounting.domain.model.FeelingStateSelection
import com.empathie.energyaccounting.domain.model.TimeSlot
import com.empathie.energyaccounting.ui.common.feelingStateName
import com.empathie.energyaccounting.ui.daily.DailyAccountScreen
import com.empathie.energyaccounting.ui.daily.DailyAccountViewModel
import com.empathie.energyaccounting.ui.theme.EmpathieTheme
import com.empathie.energyaccounting.ui.theme.ThemeMode
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h900dp")
class DailyAccountFeelingStateChipTest {
    @get:Rule val compose = createComposeRule()
    private lateinit var db: EnergyAccountingDatabase
    private lateinit var repo: EnergyAccountingRepository
    private lateinit var viewModel: DailyAccountViewModel
    private val date = LocalDate.of(2026, 11, 12)

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, EnergyAccountingDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = EnergyAccountingRepository(db)
        runBlocking { db.ensureSeeded() }
        viewModel = DailyAccountViewModel(
            repo,
            Clock.fixed(Instant.parse("2026-11-12T12:00:00Z"), ZoneOffset.UTC),
        )
    }

    @After
    fun tearDown() {
        runBlocking {
            viewModel.viewModelScope.coroutineContext[Job]?.cancelAndJoin()
            db.withTransaction { }
        }
        db.close()
    }

    private fun saveEntry(
        activity: String,
        createdAt: Long,
        feelingState: FeelingStateSelection? = null,
    ) {
        runBlocking {
            val dimension = repo.observeActiveDimensions().first().first()
            repo.saveEntry(
                Entry(
                    date = date,
                    timeSlot = TimeSlot.LATE_MORNING,
                    activity = activity,
                    situationalNote = null,
                    direction = Direction.SPEND,
                    energyValue = 10,
                    dimension = dimension,
                    createdAtEpochMillis = createdAt,
                    feelingState = feelingState,
                )
            )
        }
    }

    private fun showScreen(expectedEntries: Int) {
        compose.setContent {
            EmpathieTheme(ThemeMode.LIGHT) {
                DailyAccountScreen(viewModel)
            }
        }
        compose.waitUntil(5_000) {
            shadowOf(Looper.getMainLooper()).idle()
            viewModel.account.value.ledgerFor(TimeSlot.LATE_MORNING).entries.size == expectedEntries
        }
    }

    @Test
    fun `entry row shows depth one and two chips and omits depth three cue`() {
        saveEntry("Untagged entry", 100L)
        saveEntry("Depth one entry", 200L, FeelingStateSelection("regulated"))
        saveEntry(
            "Depth two entry",
            300L,
            FeelingStateSelection("overloaded", "fullhead", "foggy_slow"),
        )

        showScreen(expectedEntries = 3)

        compose.onNodeWithText("Regulated").assertIsDisplayed()
        compose.onNodeWithText("Overloaded · Head feels full").assertIsDisplayed()
        compose.onNodeWithText("Foggy · slow").assertDoesNotExist()
    }

    @Test
    fun `entry row omits feeling state chip when the entry is untagged`() {
        saveEntry("Untagged entry", 100L)

        showScreen(expectedEntries = 1)

        val context = ApplicationProvider.getApplicationContext<Context>()
        FeelingStateCatalog.states.forEach { state ->
            compose.onNodeWithText(feelingStateName(context, state.id)).assertDoesNotExist()
        }
    }
}
