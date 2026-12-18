# Optional Feeling State Check-in Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add an optional, bilingual (EN/IT) three-level Feeling State check-in (`Core State` → `Experience Phrase` → `Concrete Cue`) to Energy Accounting's Entry flow, persisted in Room v4 and v4 JSON backups and surfaced in Daily Account, Insights, CSV, and Practitioner PDF exports.

**Architecture:** A pure-Kotlin `FeelingStateCatalog` in `domain/model/` owns the 12 × 5 × 2 taxonomy, canonical `"state/phrase/cue"` storage keys, alias resolution, and soft-retire visibility; all 204 catalog labels plus UI copy live side-by-side in `app/translations.json`. Room stores a single nullable `feelingState` TEXT column on `entries`, `BackupSerializer` moves to schema v4 while preserving v1–v3 restores, and a dedicated Material 3 `FeelingStatePickerSheet` (12-wedge Compose `Canvas` wheel + accessible List & Search + `"Not sure"` shortcut) plugs cleanly into `AddEditEntrySheet`.

**Tech Stack:** Kotlin 2.1, Jetpack Compose Material 3, Room 2.7, Kotlinx Serialization, Coroutines/Flow, Robolectric + Compose UI tests (zero new third-party dependencies).

**Spec:** `docs/superpowers/specs/2026-12-19-feeling-state-picker-design.md`

## Global Constraints

- Kotlin 2.1, Jetpack Compose Material 3, Room 2.7, Kotlin serialization; zero new third-party dependencies, zero network/analytics.
- Single Energy Dimension per Entry and Activity Template (ADR-0003); `FeelingStateSelection` is orthogonal and never attached to `ActivityTemplate` or coupled to `Direction`, `Energy Value`, or `EnergyDimension`.
- Every user-facing string (UI copy and all 204 catalog labels) lives in `app/translations.json` with both `"en"` and `"it"`, regenerated via `./gradlew :app:syncTranslations` and verified by `TranslationCatalogTest`. Never edit generated XML/assets by hand.
- User-visible app name is **Energy Accounting**; never add "Empathie" to user-facing copy, docs, or release text. Never commit local absolute paths, real user data, or secrets.
- Non-destructive Room migration (`MIGRATION_3_4`) with migration tests; `BackupSerializer` v4 must continue restoring v1, v2, and v3 backups in both Replace and Merge modes.
- `CsvExporter` and `PractitionerPdfGenerator` remain Context-free pure-JVM testable classes.
- Accessibility: ≥ 48dp touch targets, TalkBack semantics/content descriptions on wheel wedges and icon actions, no color-only state, optional haptics via `LocalAppHaptics`, muted Warm Light/Dark colors (never alarm red), edge-to-edge safe insets, and predictive back.
- Build environment: `JAVA_HOME="$(brew --prefix openjdk@21)/libexec"` (or JDK 17+) and `ANDROID_HOME` pointing to SDK 35. Mutable device testing runs only on an emulator or the `isolatedTest` (`.uitest`) app ID.

## Review Focus

- **Diacritic & apostrophe-tolerant search:** Searching `"piu"`, `"e"`, or `"can't"` matches `"Senza più tempo"`, `"È profondamente ingiusto"`, and `"Can't switch off"` regardless of case, accents, or curly/straight apostrophes → pinned in Task 2 (`FeelingStateLabelsTest`).
- **Invalid `feelingState` handling (strict on backup, graceful on DB read):** A malformed or unknown `feelingState` in a hand-edited backup fails `BackupSerializer.restoreJson` cleanly before any write (`parseStrict`), while an unexpected value already in SQLite degrades to `null` (`parseOrNull`) without crashing the ledger → pinned in Tasks 1 & 4 (`FeelingStateCatalogTest`, `ExportAndBackupTest`).
- **Picker Clear vs. Cancel & Entry draft discard guard:** Tapping **Clear** commits `null` and closes the picker (no dead-end when editing an existing state), Close/Back discards uncommitted picker edits, and changing only `feelingState` marks `draftHasUnsavedChanges == true` → pinned in Tasks 6 & 7 (`FeelingStatePickerSheetTest`, `DailyAccountViewModelTest`).
- **Template isolation & slot-move preservation:** Applying an `ActivityTemplate` never wipes `feelingState`, changing `feelingState` never sets `hasModifiedTemplateDefaults`, and `moveEntry` preserves `feelingState` untouched → pinned in Tasks 3 & 7 (`EnergyAccountingRepositoryTest`, `DailyAccountViewModelTest`).
- **Backward-compatible v1–v4 Merge/Replace restores & CSV stability:** Restoring v1/v2/v3 backups populates `feelingState = null`, v4 Merge deduplication distinguishes entries with vs. without `feelingState`, and CSV keeps columns 1–7 unchanged with `"Feeling State"` appended as column 8 → pinned in Task 4 (`ExportAndBackupTest`).

---

### Task 1: Domain Model, Catalog & Documentation

**Files:**
- Create: `app/src/main/kotlin/com/empathie/energyaccounting/domain/model/FeelingState.kt`
- Modify: `app/src/main/kotlin/com/empathie/energyaccounting/domain/model/Entry.kt:14-98`
- Modify: `GLOSSARY.md`
- Create: `docs/adr/0004-optional-feeling-state-on-entry.md`
- Test: `app/src/test/kotlin/com/empathie/energyaccounting/domain/FeelingStateCatalogTest.kt`
- Test: `app/src/test/kotlin/com/empathie/energyaccounting/domain/DomainModelTest.kt`

**Interfaces:**
- Consumes: existing `Entry` class in `domain/model/Entry.kt`.
- Produces:
  - `data class FeelingStateSelection(val stateId: String, val phraseId: String? = null, val cueId: String? = null)` with `fun toStorageKey(): String`
  - `data class FeelingCueSpec(val id: String, val labelKey: String, val isRetired: Boolean = false)`
  - `data class FeelingPhraseSpec(val id: String, val labelKey: String, val cues: List<FeelingCueSpec>, val isRetired: Boolean = false)`
  - `data class FeelingStateSpec(val id: String, val nameKey: String, val emotionKey: String, val phrases: List<FeelingPhraseSpec>, val isRetired: Boolean = false)`
  - `object FeelingStateCatalog`:
    - `val states: List<FeelingStateSpec>` (12 states in clockwise order from Appendix A of the spec)
    - `val NOT_SURE_SELECTION: FeelingStateSelection` (`FeelingStateSelection("disconnected", "dunno")`)
    - `fun findState(stateId: String): FeelingStateSpec?`
    - `fun findPhrase(stateId: String, phraseId: String): FeelingPhraseSpec?`
    - `fun findCue(stateId: String, phraseId: String, cueId: String): FeelingCueSpec?`
    - `fun parseOrNull(raw: String?, aliases: Map<String, String> = defaultAliases): FeelingStateSelection?`
    - `fun parseStrict(raw: String?, aliases: Map<String, String> = defaultAliases): FeelingStateSelection?`
    - `fun visibleStates(selectedStateId: String?, allStates: List<FeelingStateSpec> = states): List<FeelingStateSpec>`
    - `fun visiblePhrases(state: FeelingStateSpec, selectedPhraseId: String?): List<FeelingPhraseSpec>`
    - `fun visibleCues(phrase: FeelingPhraseSpec, selectedCueId: String?): List<FeelingCueSpec>`
  - `Entry(..., feelingState: FeelingStateSelection? = null)`

- [ ] **Step 1: Write failing unit tests for `FeelingStateCatalog` and `Entry.feelingState`**

Create `app/src/test/kotlin/com/empathie/energyaccounting/domain/FeelingStateCatalogTest.kt` and add tests to `DomainModelTest.kt` asserting:
- `FeelingStateCatalog.states` has 12 unique states in clockwise order (`regulated` .. `shame`), each with 5 unique phrases, each phrase with 2 unique cues (60 phrases, 120 cues total), and `NOT_SURE_SELECTION == FeelingStateSelection("disconnected", "dunno")`.
- `FeelingStateSelection` rejects blank `stateId` and rejects `cueId != null` when `phraseId == null`.
- `toStorageKey()` / `parseStrict()` / `parseOrNull()` round-trip depth 1 (`"overloaded"`), depth 2 (`"overloaded/fullhead"`), and depth 3 (`"overloaded/fullhead/foggy_slow"`).
- `parseOrNull(null)` and `parseOrNull("  ")` return `null`; `parseOrNull("unknown/x")` and `parseOrNull("overloaded/dunno")` return `null`; `parseStrict` throws `IllegalArgumentException` on malformed (`"a/b/c/d"`, `"overloaded/"`) or unknown IDs.
- Alias resolution: `parseStrict("legacy_state/old_phrase", aliases = mapOf("legacy_state/old_phrase" to "overloaded/fullhead"))` returns `FeelingStateSelection("overloaded", "fullhead")`.
- Soft-retire visibility: `visibleStates` hides `isRetired = true` states when `selectedStateId = null`, and keeps the retired state visible when `selectedStateId` matches it (same for `visiblePhrases` and `visibleCues`); `parseStrict` still accepts retired items.
- In `DomainModelTest.kt`: `Entry` defaults `feelingState` to `null`, preserves it across `copy()`, and includes it in `equals()`/`hashCode()`.

- [ ] **Step 2: Run tests to verify they fail**

Run: `./gradlew :app:testDebugUnitTest --tests "com.empathie.energyaccounting.domain.FeelingStateCatalogTest" --tests "com.empathie.energyaccounting.domain.DomainModelTest"`
Expected: FAIL (unresolved `FeelingStateCatalog`, `FeelingStateSelection`, and `Entry.feelingState`).

- [ ] **Step 3: Implement `FeelingState.kt`, update `Entry.kt`, and update docs**

- Implement `FeelingStateSelection`, `FeelingStateSpec`, `FeelingPhraseSpec`, `FeelingCueSpec`, and `FeelingStateCatalog` in `app/src/main/kotlin/com/empathie/energyaccounting/domain/model/FeelingState.kt` with the exact 12 × 5 × 2 IDs from Appendix A of `docs/superpowers/specs/2026-12-19-feeling-state-picker-design.md`, key naming `feeling_state_<stateId>`, `feeling_emo_<stateId>`, `feeling_phrase_<stateId>_<phraseId>`, `feeling_cue_<stateId>_<phraseId>_<cueId>`, and `private val defaultAliases: Map<String, String> = emptyMap()`.
- Add `val feelingState: FeelingStateSelection? = null` to `Entry` in `app/src/main/kotlin/com/empathie/energyaccounting/domain/model/Entry.kt` (updating constructor, `copy`, `equals`, `hashCode`, `toString`).
- Add **Feeling State** entry under `### Activities & Context` in `GLOSSARY.md` and create `docs/adr/0004-optional-feeling-state-on-entry.md` recording orthogonality to `EnergyDimension`, single path per Entry, exclusion from `ActivityTemplate`, and alias/soft-retire evolution.

- [ ] **Step 4: Run tests to verify they pass**

Run: `./gradlew :app:testDebugUnitTest --tests "com.empathie.energyaccounting.domain.FeelingStateCatalogTest" --tests "com.empathie.energyaccounting.domain.DomainModelTest"`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/kotlin/com/empathie/energyaccounting/domain/model/FeelingState.kt \
  app/src/main/kotlin/com/empathie/energyaccounting/domain/model/Entry.kt \
  app/src/test/kotlin/com/empathie/energyaccounting/domain/FeelingStateCatalogTest.kt \
  app/src/test/kotlin/com/empathie/energyaccounting/domain/DomainModelTest.kt \
  GLOSSARY.md docs/adr/0004-optional-feeling-state-on-entry.md
git commit -m "feat: add FeelingState domain model, catalog, glossary entry, and ADR-0004"
```

---

### Task 2: Bilingual Translations, Muted State Palette & Label/Search Helpers

**Files:**
- Modify: `app/translations.json` (plus regenerated `app/src/main/res/values/strings.xml`, `app/src/main/res/values-it/strings.xml`, `app/src/main/assets/translations.json` via `:app:syncTranslations`)
- Modify: `app/src/main/kotlin/com/empathie/energyaccounting/ui/theme/Color.kt:1-49`
- Modify: `app/src/main/kotlin/com/empathie/energyaccounting/ui/theme/Theme.kt:24-128`
- Create: `app/src/main/kotlin/com/empathie/energyaccounting/ui/common/FeelingStateLabels.kt`
- Test: `app/src/test/kotlin/com/empathie/energyaccounting/data/TranslationCatalogTest.kt`
- Test: `app/src/test/kotlin/com/empathie/energyaccounting/ui/common/FeelingStateLabelsTest.kt`

**Interfaces:**
- Consumes: `FeelingStateCatalog`, `FeelingStateSelection`, `FeelingStateSpec`, `FeelingPhraseSpec`, `FeelingCueSpec` (Task 1); `EmpathieColors`, `LocalEmpathieColors`.
- Produces:
  - `EmpathieColors.feelingStateColors: Map<String, Color>` (all 12 state IDs mapped to exact Warm Light / Dark hex values from the spec)
  - `data class FeelingSearchMatch(val state: FeelingStateSpec, val phrase: FeelingPhraseSpec)`
  - In `ui/common/FeelingStateLabels.kt`:
    - `fun feelingStateColor(colors: EmpathieColors, stateId: String): Color`
    - `fun feelingStateName(context: Context, stateId: String): String`
    - `fun feelingEmotionSubtitle(context: Context, stateId: String): String`
    - `fun feelingPhraseLabel(context: Context, stateId: String, phraseId: String): String`
    - `fun feelingCueLabel(context: Context, stateId: String, phraseId: String, cueId: String): String`
    - `fun formatFeelingStateCompact(context: Context, selection: FeelingStateSelection): String` (depth 1: `"State"`; depth 2–3: `"State · Phrase"`)
    - `fun formatFeelingStateFull(context: Context, selection: FeelingStateSelection): String` (joins present levels `"State"`, `"State · Phrase"`, `"State · Phrase · Cue"`)
    - `fun buildFeelingStateLabelMap(context: Context): Map<String, String>` (keyed by canonical segment path `"<stateId>"`, `"<stateId>/<phraseId>"`, and `"<stateId>/<phraseId>/<cueId>"` → localized segment label, for Context-free `PdfLabels` / `CsvExporter` callers)
    - `fun searchFeelingPhrases(context: Context, query: String, visibleStates: List<FeelingStateSpec> = FeelingStateCatalog.visibleStates(null)): List<FeelingSearchMatch>` (case-insensitive, Unicode NFD diacritic-insensitive, curly/straight apostrophe normalized)

- [ ] **Step 1: Write failing tests for translation parity, formatting, palette, and diacritic-tolerant search**

- Extend `TranslationCatalogTest.kt` to assert that every `nameKey`, `emotionKey`, phrase `labelKey`, and cue `labelKey` in `FeelingStateCatalog.states` exists in `translations.json` with non-blank `"en"` and `"it"`, and resolves to a real `R.string.*` resource in both English and Italian `ConfigurationContext`s.
- Create `app/src/test/kotlin/com/empathie/energyaccounting/ui/common/FeelingStateLabelsTest.kt` (Robolectric) asserting:
  - `formatFeelingStateCompact` returns `"Overloaded"` (depth 1) and `"Overloaded · Head feels full"` (depth 2 and depth 3, omitting cue).
  - `formatFeelingStateFull` returns `"Overloaded · Head feels full · Foggy · slow"` (EN) and `"Sovraccarico · Testa troppo piena · Nebbia · lento"` (IT).
  - `searchFeelingPhrases` matches `"piu"` → `overloaded/notime` (*"Senza più tempo"*) in IT, `"e profondamente"` → `dysregulated/unfair` (*"È profondamente ingiusto"*) in IT, `"can't"` and `"can’t"` → `overloaded/switchoff` (*"Can't switch off"*) in EN, and matches by cue text (`"foggy"` → `overloaded/fullhead`).
  - `FeelingStateColorsLight` and `FeelingStateColorsDark` contain entries for all 12 `FeelingStateCatalog.states` IDs.

- [ ] **Step 2: Run tests to verify they fail**

Run: `./gradlew :app:testDebugUnitTest --tests "com.empathie.energyaccounting.data.TranslationCatalogTest" --tests "com.empathie.energyaccounting.ui.common.FeelingStateLabelsTest"`
Expected: FAIL (missing translation keys and unresolved `FeelingStateLabels`).

- [ ] **Step 3: Add translations, sync resources, add theme colors, and implement `FeelingStateLabels.kt`**

- Add UI keys to `app/translations.json` (`feeling_state_section`, `feeling_state_empty_title`, `feeling_state_empty_subtitle`, `feeling_state_picker_title`, `feeling_state_mode_wheel`, `feeling_state_mode_list`, `feeling_state_search_placeholder`, `feeling_state_not_sure`, `feeling_state_wheel_center_top`, `feeling_state_wheel_center_bottom`, `feeling_state_step2_hint`, `feeling_state_all_states`, `feeling_state_clear`, `feeling_state_use_prefix`, `feeling_state_use_empty`, `feeling_state_no_results`, `clear_feeling_state`, `insights_frequent_states`, `insights_states_tagged_subtitle` [`"%1$d of %2$d entries"` / `"%1$d voci su %2$d"`], `pdf_feeling_state_prefix` [`"State"` / `"Stato"`], `pdf_frequent_states`) plus all 204 catalog keys from Appendix A of the spec.
- Run `./gradlew :app:syncTranslations`.
- Add `FeelingStateColorsLight` and `FeelingStateColorsDark` (exact hexes from spec table) in `Color.kt` and expose `feelingStateColors: Map<String, Color>` on `EmpathieColors` in `Theme.kt`.
- Implement `FeelingStateLabels.kt` using an explicit `when` or resource-ID map to `R.string.*` (avoiding `resources.getIdentifier` reflection so R8/Proguard release builds never strip strings) and Unicode `Normalizer.Form.NFD` + combining-mark stripping + `’`→`'` normalization in `searchFeelingPhrases`.

- [ ] **Step 4: Run tests to verify they pass**

Run: `./gradlew :app:testDebugUnitTest --tests "com.empathie.energyaccounting.data.TranslationCatalogTest" --tests "com.empathie.energyaccounting.ui.common.FeelingStateLabelsTest"`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add app/translations.json app/src/main/res/values/strings.xml \
  app/src/main/res/values-it/strings.xml app/src/main/assets/translations.json \
  app/src/main/kotlin/com/empathie/energyaccounting/ui/theme/Color.kt \
  app/src/main/kotlin/com/empathie/energyaccounting/ui/theme/Theme.kt \
  app/src/main/kotlin/com/empathie/energyaccounting/ui/common/FeelingStateLabels.kt \
  app/src/test/kotlin/com/empathie/energyaccounting/data/TranslationCatalogTest.kt \
  app/src/test/kotlin/com/empathie/energyaccounting/ui/common/FeelingStateLabelsTest.kt
git commit -m "feat: add bilingual feeling state catalog translations, palette, and search helpers"
```

---

### Task 3: Room v3 → v4 Migration & Repository Mapping

**Files:**
- Modify: `app/src/main/kotlin/com/empathie/energyaccounting/data/local/entity/EntryEntity.kt:31-42`
- Modify: `app/src/main/kotlin/com/empathie/energyaccounting/data/local/EnergyAccountingDatabase.kt:14-94`
- Modify: `app/src/main/kotlin/com/empathie/energyaccounting/data/local/DatabaseProvider.kt:18-30`
- Modify: `app/src/main/kotlin/com/empathie/energyaccounting/data/repository/EnergyAccountingRepository.kt:299-324`
- Test: `app/src/test/kotlin/com/empathie/energyaccounting/data/EnergyAccountingDaoTest.kt`
- Test: `app/src/test/kotlin/com/empathie/energyaccounting/data/EnergyAccountingRepositoryTest.kt`

**Interfaces:**
- Consumes: `Entry.feelingState`, `FeelingStateCatalog.parseOrNull`, `FeelingStateSelection.toStorageKey` (Task 1).
- Produces:
  - `EntryEntity.feelingState: String? = null`
  - `EnergyAccountingDatabase` at `version = 4` with `val MIGRATION_3_4: Migration`
  - `DatabaseProvider.get(context)` registering `MIGRATION_1_2`, `MIGRATION_2_3`, `MIGRATION_3_4`
  - `EnergyAccountingRepository` round-tripping `Entry.feelingState` across save, edit, observe, and `moveEntry`.

- [ ] **Step 1: Write failing migration and repository tests**

- In `EnergyAccountingDaoTest.kt`: add `MIGRATION_3_4 preserves existing v3 entries with null feelingState and accepts new feelingState values` (building a real v3 SQLite file via `FrameworkSQLiteOpenHelperFactory`, inserting a v3 entry, opening Room with `MIGRATION_3_4`, asserting existing entry has `feelingState == null` and newly inserted entry with `"overloaded/fullhead/foggy_slow"` reads back intact).
- In `EnergyAccountingRepositoryTest.kt`: add tests asserting:
  - `saveEntry` persists and updates `feelingState` at depth 1, 2, 3, and `null`, and never stores or modifies `ActivityTemplate` with feeling state.
  - `moveEntry` across Time Slots preserves `feelingState` untouched.
  - A raw unrecognized `feelingState` value written directly via DAO degrades gracefully to `null` when mapped via `observeDailyAccount` (never throws).

- [ ] **Step 2: Run tests to verify they fail**

Run: `./gradlew :app:testDebugUnitTest --tests "com.empathie.energyaccounting.data.EnergyAccountingDaoTest" --tests "com.empathie.energyaccounting.data.EnergyAccountingRepositoryTest"`
Expected: FAIL (`MIGRATION_3_4` and `EntryEntity.feelingState` missing).

- [ ] **Step 3: Implement Room v4 migration and repository mapping**

- Add `@ColumnInfo(defaultValue = "NULL") val feelingState: String? = null` to `EntryEntity`.
- Bump `EnergyAccountingDatabase` to `version = 4` and add `MIGRATION_3_4`: `ALTER TABLE \`entries\` ADD COLUMN \`feelingState\` TEXT`.
- Register `EnergyAccountingDatabase.MIGRATION_3_4` in `DatabaseProvider.get(context)`.
- Map `feelingState = FeelingStateCatalog.parseOrNull(entry.feelingState)` in `EntryWithDimensions.toDomainEntry()` and `feelingState = feelingState?.toStorageKey()` in `Entry.toEntity()` inside `EnergyAccountingRepository.kt`.

- [ ] **Step 4: Run tests to verify they pass**

Run: `./gradlew :app:testDebugUnitTest --tests "com.empathie.energyaccounting.data.EnergyAccountingDaoTest" --tests "com.empathie.energyaccounting.data.EnergyAccountingRepositoryTest"`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/kotlin/com/empathie/energyaccounting/data/local/entity/EntryEntity.kt \
  app/src/main/kotlin/com/empathie/energyaccounting/data/local/EnergyAccountingDatabase.kt \
  app/src/main/kotlin/com/empathie/energyaccounting/data/local/DatabaseProvider.kt \
  app/src/main/kotlin/com/empathie/energyaccounting/data/repository/EnergyAccountingRepository.kt \
  app/src/test/kotlin/com/empathie/energyaccounting/data/EnergyAccountingDaoTest.kt \
  app/src/test/kotlin/com/empathie/energyaccounting/data/EnergyAccountingRepositoryTest.kt
git commit -m "feat: add Room v4 feelingState column, MIGRATION_3_4, and repository mapping"
```

---

### Task 4: Backup v4, CSV Export & Practitioner PDF

**Files:**
- Modify: `app/src/main/kotlin/com/empathie/energyaccounting/data/export/BackupSerializer.kt:60-171,247-373`
- Modify: `app/src/main/kotlin/com/empathie/energyaccounting/data/export/CsvExporter.kt:15-45`
- Modify: `app/src/main/kotlin/com/empathie/energyaccounting/data/export/PdfLabels.kt:15-112`
- Modify: `app/src/main/kotlin/com/empathie/energyaccounting/data/export/PractitionerPdfGenerator.kt:41-112`
- Modify: `app/src/main/kotlin/com/empathie/energyaccounting/ui/manage/ManageExportViewModel.kt:219-224`
- Modify: `app/src/main/kotlin/com/empathie/energyaccounting/ui/manage/ManageExportScreen.kt:215-228`
- Test: `app/src/test/kotlin/com/empathie/energyaccounting/data/ExportAndBackupTest.kt`
- Test: `app/src/test/kotlin/com/empathie/energyaccounting/ui/ManageExportViewModelTest.kt`

**Interfaces:**
- Consumes: `FeelingStateCatalog.parseStrict`, `Entry.feelingState`, `EntryEntity.feelingState` (Tasks 1 & 3); `formatFeelingStateFull`, `buildFeelingStateLabelMap` (Task 2).
- Produces:
  - `BackupSerializer.CURRENT_SCHEMA_VERSION = 4` and `EntryRecord.feelingState: String? = null`
  - `CsvExporter.exportEntries(entries: List<Entry>, dimensionLabel: (EnergyDimension) -> String = { it.name }, feelingStateLabel: (FeelingStateSelection) -> String = { it.toStorageKey() }): String`
  - `PdfLabels(..., feelingStatePrefix: String = "State", frequentStates: String = "Frequent states", feelingStateLabels: Map<String, String> = emptyMap())` with `fun resolveFeelingState(selection: FeelingStateSelection): String` and `fun resolveFeelingStateName(stateId: String): String`
  - `ManageExportViewModel.buildCsv(dimensionLabel: (EnergyDimension) -> String = { it.name }, feelingStateLabel: (FeelingStateSelection) -> String = { it.toStorageKey() }): ByteArray`

- [ ] **Step 1: Write failing backup, CSV, and PDF tests**

In `ExportAndBackupTest.kt` (and `ManageExportViewModelTest.kt`), add tests asserting:
- `BackupSerializer.exportJson()` emits `schemaVersion = 4` with `feelingState` persisted on tagged entries and `null` on untagged ones; Replace and Merge restore round-trip `feelingState`.
- Restoring existing v1, v2, and v3 backups succeeds with `feelingState = null`.
- `BackupSerializer.restoreJson()` rejects a v4 backup containing an unknown or malformed `feelingState` (e.g. `"bogus/state"` or `"overloaded/"`) before mutating the database.
- Merge restore deduplicates identical entries with the same `feelingState`, while preserving two otherwise-identical entries where one has a `feelingState` and one does not.
- `CsvExporter.exportEntries` header ends with `"Dimension,Feeling State"` (columns 1–7 unchanged), emits escaped localized `"Overloaded · Head feels full · Foggy · slow"` for tagged entries and empty cell for `null`.
- `PractitionerPdfGenerator.generateReport` includes the localized state line inside the Activity cell when present (and omits it when `null`).

- [ ] **Step 2: Run tests to verify they fail**

Run: `./gradlew :app:testDebugUnitTest --tests "com.empathie.energyaccounting.data.ExportAndBackupTest" --tests "com.empathie.energyaccounting.ui.ManageExportViewModelTest"`
Expected: FAIL (schema version 3, missing CSV 8th column, missing PDF feeling state label).

- [ ] **Step 3: Implement Backup v4, CSV column, and Practitioner PDF rendering**

- In `BackupSerializer.kt`: bump `CURRENT_SCHEMA_VERSION = 4`, add `val feelingState: String? = null` to `EntryRecord`, accept `2, 3, 4` in `decodePayload`, validate non-null `record.feelingState` via `FeelingStateCatalog.parseStrict(record.feelingState)` (storing canonical normalized key on insert), and append `feelingState.orEmpty()` to `EntryEntity.naturalKey()`.
- In `CsvExporter.kt`: append `"Feeling State"` to `HEADER` and add `feelingStateLabel` parameter.
- In `PdfLabels.kt`: add `feelingStatePrefix`, `frequentStates`, and `feelingStateLabels` (populated via `buildFeelingStateLabelMap(context)` in `PdfLabels.from(context)` and plain English fallback in `PdfLabels.english`), plus `resolveFeelingState(selection)` and `resolveFeelingStateName(stateId)`.
- In `PractitionerPdfGenerator.kt`: render `"\n${labels.feelingStatePrefix}: ${labels.resolveFeelingState(state)}"` inside the Activity cell when `entry.feelingState != null` (keeping the 4-column A4 table layout unchanged).
- Wire `formatFeelingStateFull(context, it)` into `ManageExportScreen.kt`'s `viewModel.buildCsv(...)` call.

- [ ] **Step 4: Run tests to verify they pass**

Run: `./gradlew :app:testDebugUnitTest --tests "com.empathie.energyaccounting.data.ExportAndBackupTest" --tests "com.empathie.energyaccounting.ui.ManageExportViewModelTest"`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/kotlin/com/empathie/energyaccounting/data/export/BackupSerializer.kt \
  app/src/main/kotlin/com/empathie/energyaccounting/data/export/CsvExporter.kt \
  app/src/main/kotlin/com/empathie/energyaccounting/data/export/PdfLabels.kt \
  app/src/main/kotlin/com/empathie/energyaccounting/data/export/PractitionerPdfGenerator.kt \
  app/src/main/kotlin/com/empathie/energyaccounting/ui/manage/ManageExportViewModel.kt \
  app/src/main/kotlin/com/empathie/energyaccounting/ui/manage/ManageExportScreen.kt \
  app/src/test/kotlin/com/empathie/energyaccounting/data/ExportAndBackupTest.kt \
  app/src/test/kotlin/com/empathie/energyaccounting/ui/ManageExportViewModelTest.kt
git commit -m "feat: include feelingState in v4 backups, CSV export, and practitioner PDF"
```

---

### Task 5: Insights Aggregation & Frequent States Card

**Files:**
- Modify: `app/src/main/kotlin/com/empathie/energyaccounting/domain/model/PeriodInsights.kt:48-65`
- Modify: `app/src/main/kotlin/com/empathie/energyaccounting/domain/service/InsightsCalculator.kt:23-110`
- Modify: `app/src/main/kotlin/com/empathie/energyaccounting/data/export/PractitionerPdfGenerator.kt:102-112`
- Modify: `app/src/main/kotlin/com/empathie/energyaccounting/ui/insights/InsightsScreen.kt:188-246`
- Test: `app/src/test/kotlin/com/empathie/energyaccounting/domain/InsightsCalculatorTest.kt`
- Test: `app/src/test/kotlin/com/empathie/energyaccounting/ui/InsightsScreenTest.kt`
- Test: `app/src/test/kotlin/com/empathie/energyaccounting/data/ExportAndBackupTest.kt`

**Interfaces:**
- Consumes: `Entry.feelingState`, `FeelingStateCatalog.states` (Task 1); `feelingStateName`, `feelingStateColor`, `formatFeelingStateCompact` (Task 2); `PdfLabels.frequentStates` & `resolveFeelingStateName` (Task 4).
- Produces:
  - `data class FeelingStateSummary(val stateId: String, val entryCount: Int, val sharePercent: Int, val totalSpend: Int, val totalGain: Int)`
  - `PeriodInsights(..., val totalEntriesCount: Int = 0, val taggedFeelingStateCount: Int = 0, val byFeelingState: List<FeelingStateSummary> = emptyList())`

- [ ] **Step 1: Write failing Insights calculator, UI, and PDF summary tests**

- In `InsightsCalculatorTest.kt`: assert that for a period with 5 total entries where 3 have states (2 `overloaded` at different depths, 1 `regulated`), `totalEntriesCount == 5`, `taggedFeelingStateCount == 3`, `byFeelingState` has `overloaded` (`entryCount = 2`, `sharePercent = 67`) before `regulated` (`entryCount = 1`, `sharePercent = 33`), ties break by `FeelingStateCatalog.states` order, and when no entries have states `byFeelingState` is empty.
- In `InsightsScreenTest.kt`: assert that when no entries have feeling states the **Frequent states** card is NOT rendered; when entries have states, the card renders the `"2 of 5 entries"` subtitle, localized state names, and counts/percentages, and dimension-filtered entries display their compact feeling state label.
- In `ExportAndBackupTest.kt`: assert Practitioner PDF includes the **Frequent states** section when `insights.byFeelingState` is non-empty and omits it when empty.

- [ ] **Step 2: Run tests to verify they fail**

Run: `./gradlew :app:testDebugUnitTest --tests "com.empathie.energyaccounting.domain.InsightsCalculatorTest" --tests "com.empathie.energyaccounting.ui.InsightsScreenTest" --tests "com.empathie.energyaccounting.data.ExportAndBackupTest"`
Expected: FAIL (missing `byFeelingState` and Frequent states UI).

- [ ] **Step 3: Implement Insights aggregation, Frequent states card, and PDF summary bullets**

- Add `FeelingStateSummary` and the three defaulted fields to `PeriodInsights.kt`.
- Compute `totalEntriesCount`, `taggedFeelingStateCount`, and `byFeelingState` (grouped by top-level `stateId`, `sharePercent` over `taggedFeelingStateCount`, ordered by `entryCount DESC` then catalog index) in `InsightsCalculator.calculate`.
- In `InsightsScreen.kt`: render a **Frequent states** `SectionCard` after **By time slot** only when `insights.byFeelingState.isNotEmpty()`, showing the `"<tagged> of <total> entries"` subtitle (`R.string.insights_states_tagged_subtitle`) and rows with muted state dot, localized name, `"$count · $sharePercent%"`, and proportional bar in `feelingStateColor(colors, summary.stateId)`. In the dimension-filtered entry list, append `" · ${formatFeelingStateCompact(context, it)}"` when `entry.feelingState != null`.
- In `PractitionerPdfGenerator.kt`: when `insights.byFeelingState.isNotEmpty()`, append a `labels.frequentStates` section listing `"${labels.resolveFeelingStateName(it.stateId)}: ${it.entryCount} (${it.sharePercent}%)"`.

- [ ] **Step 4: Run tests to verify they pass**

Run: `./gradlew :app:testDebugUnitTest --tests "com.empathie.energyaccounting.domain.InsightsCalculatorTest" --tests "com.empathie.energyaccounting.ui.InsightsScreenTest" --tests "com.empathie.energyaccounting.data.ExportAndBackupTest"`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/kotlin/com/empathie/energyaccounting/domain/model/PeriodInsights.kt \
  app/src/main/kotlin/com/empathie/energyaccounting/domain/service/InsightsCalculator.kt \
  app/src/main/kotlin/com/empathie/energyaccounting/ui/insights/InsightsScreen.kt \
  app/src/main/kotlin/com/empathie/energyaccounting/data/export/PractitionerPdfGenerator.kt \
  app/src/test/kotlin/com/empathie/energyaccounting/domain/InsightsCalculatorTest.kt \
  app/src/test/kotlin/com/empathie/energyaccounting/ui/InsightsScreenTest.kt \
  app/src/test/kotlin/com/empathie/energyaccounting/data/ExportAndBackupTest.kt
git commit -m "feat: add Frequent states aggregation and Insights/PDF summary"
```

---

### Task 6: Feeling State Picker Modal Bottom Sheet (`FeelingStatePickerSheet` & `FeelingStateWheel`)

**Files:**
- Create: `app/src/main/kotlin/com/empathie/energyaccounting/ui/daily/FeelingStateWheel.kt`
- Create: `app/src/main/kotlin/com/empathie/energyaccounting/ui/daily/FeelingStatePickerSheet.kt`
- Test: `app/src/test/kotlin/com/empathie/energyaccounting/ui/daily/FeelingStatePickerSheetTest.kt`

**Interfaces:**
- Consumes: `FeelingStateCatalog`, `FeelingStateSelection`, `FeelingStateSpec` (Task 1); `FeelingStateLabels` & `EmpathieColors.feelingStateColors` (Task 2); `LocalAppHaptics`.
- Produces:
  - `@Composable internal fun MiniFeelingWheel(activeStateId: String?, modifier: Modifier = Modifier)` (12-segment muted ring icon for `AddEditEntrySheet` trigger card)
  - `internal fun hitTestWheelSegment(dx: Float, dy: Float, innerRadius: Float, outerRadius: Float, segmentCount: Int): Int?` (pure math helper for clockwise 12-o'clock wedge hit-testing)
  - `@Composable internal fun FeelingStatePickerSheet(initialSelection: FeelingStateSelection?, onConfirm: (FeelingStateSelection?) -> Unit, onDismiss: () -> Unit)`

- [ ] **Step 1: Write failing unit & Compose UI tests for wheel hit-testing and picker flows**

Create `app/src/test/kotlin/com/empathie/energyaccounting/ui/daily/FeelingStatePickerSheetTest.kt` (Robolectric + Compose `createComposeRule`) asserting:
- `hitTestWheelSegment` returns `null` inside `innerRadius` or outside `outerRadius`, `0` just clockwise of 12 o'clock, `3` just past 3 o'clock, `6` just past 6 o'clock, `9` just past 9 o'clock.
- Stopping at depth 1 (List mode → tap `Overloaded` → tap **Use**) invokes `onConfirm(FeelingStateSelection("overloaded"))`.
- Stopping at depth 2 (tap `Overloaded` → tap `Head feels full` → tap **Use**) invokes `onConfirm(FeelingStateSelection("overloaded", "fullhead"))`.
- Depth 3 toggle (tap `Foggy · slow` → tap **Use**) invokes `onConfirm(FeelingStateSelection("overloaded", "fullhead", "foggy_slow"))`; tapping the active phrase again collapses back to depth 1.
- **"Not sure"** shortcut immediately selects `disconnected/dunno` so tapping **Use** invokes `onConfirm(FeelingStateCatalog.NOT_SURE_SELECTION)`.
- Search field filters phrases across states (e.g., typing `"noise"` shows `"Too much noise or light"` tagged `"Overloaded"`; selecting it clears search and shows its cues).
- **Clear** button: when opened with `initialSelection = FeelingStateSelection("overloaded", "fullhead")`, tapping **Clear** immediately invokes `onConfirm(null)`.
- **Cancel / Close**: when opened with `initialSelection = FeelingStateSelection("regulated")`, changing to `overloaded` and tapping Close (`×`) invokes `onDismiss()` without calling `onConfirm`.

- [ ] **Step 2: Run tests to verify they fail**

Run: `./gradlew :app:testDebugUnitTest --tests "com.empathie.energyaccounting.ui.daily.FeelingStatePickerSheetTest"`
Expected: FAIL (unresolved `FeelingStatePickerSheet` and `hitTestWheelSegment`).

- [ ] **Step 3: Implement `FeelingStateWheel.kt` and `FeelingStatePickerSheet.kt`**

- In `FeelingStateWheel.kt`:
  - Implement `hitTestWheelSegment` (atan2 with `-90°` top origin, clockwise positive).
  - Implement `MiniFeelingWheel` (28dp Canvas ring highlighting `activeStateId` at full opacity and dimming others to 0.22f, or all at 0.85f when `null`).
  - Implement `FeelingStateWheel` (one-ring Compose `Canvas` donut ~248dp with centered state/emotion disc, `pointerInput` tap hit-test with `haptics.tick()`, plus accessible semantic actions / focusable overlay targets for TalkBack traversal).
- In `FeelingStatePickerSheet.kt`:
  - Material 3 `ModalBottomSheet` (`skipPartiallyExpanded = true`, safe vertical insets) holding local `var localSelection by remember(initialSelection) { mutableStateOf(initialSelection) }`, `mode` (`WHEEL` / `LIST`), and `searchQuery`.
  - Keep header + sticky footer (**Clear** + **Use**) outside the `verticalScroll` body so action buttons remain visible on short screens.
  - **Clear** is enabled when `initialSelection != null || localSelection != null` and calls `onConfirm(null)`; **Use** is enabled when `localSelection != null` and calls `onConfirm(localSelection)`; Close / `onDismissRequest` calls `onDismiss()`.
  - Filter displayed items via `FeelingStateCatalog.visibleStates` / `visiblePhrases` / `visibleCues` using `initialSelection` so editing a historical entry with a retired item keeps it visible.

- [ ] **Step 4: Run tests to verify they pass**

Run: `./gradlew :app:testDebugUnitTest --tests "com.empathie.energyaccounting.ui.daily.FeelingStatePickerSheetTest"`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/kotlin/com/empathie/energyaccounting/ui/daily/FeelingStateWheel.kt \
  app/src/main/kotlin/com/empathie/energyaccounting/ui/daily/FeelingStatePickerSheet.kt \
  app/src/test/kotlin/com/empathie/energyaccounting/ui/daily/FeelingStatePickerSheetTest.kt
git commit -m "feat: add FeelingStatePickerSheet with interactive wheel, list/search, and Not sure shortcut"
```

---

### Task 7: Wire Into `DailyAccountViewModel`, `AddEditEntrySheet` & `DailyAccountScreen`

**Files:**
- Modify: `app/src/main/kotlin/com/empathie/energyaccounting/ui/daily/DailyAccountViewModel.kt:32-44,179-319`
- Modify: `app/src/main/kotlin/com/empathie/energyaccounting/ui/daily/AddEditEntrySheet.kt:70-200`
- Modify: `app/src/main/kotlin/com/empathie/energyaccounting/ui/daily/DailyAccountScreen.kt:234-256,626-682`
- Test: `app/src/test/kotlin/com/empathie/energyaccounting/ui/DailyAccountViewModelTest.kt`
- Test: `app/src/test/kotlin/com/empathie/energyaccounting/ui/AddEditEntrySheetTest.kt`

**Interfaces:**
- Consumes: `FeelingStateSelection` (Task 1); `formatFeelingStateCompact`, `feelingStateName`, `feelingEmotionSubtitle`, `feelingCueLabel`, `feelingStateColor` (Task 2); `FeelingStatePickerSheet`, `MiniFeelingWheel` (Task 6).
- Produces:
  - `EntryDraftState.feelingState: FeelingStateSelection? = null`
  - `DailyAccountViewModel.onFeelingStateChange(selection: FeelingStateSelection?)`
  - `AddEditEntrySheet(..., onFeelingStateChange: (FeelingStateSelection?) -> Unit)`
  - `EntryRow` displaying compact depth 1–2 feeling state chip when `entry.feelingState != null`.

- [ ] **Step 1: Write failing ViewModel and Entry sheet/row tests**

- In `DailyAccountViewModelTest.kt`: add tests asserting:
  - `onFeelingStateChange` sets `draftState.value?.feelingState`, flips `draftHasUnsavedChanges == true`, and `saveDraft()` persists it to the repository.
  - `openEditEntrySheet(entry)` populates `draft.feelingState` from the saved `Entry`.
  - Applying an `ActivityTemplate` preserves an already-selected `feelingState`, and changing `feelingState` on a template-matched draft does NOT set `hasModifiedTemplateDefaults = true`.
  - Setting `feelingState` never mutates `direction`, `energyValue`, or `selectedDimensionId`.
- In `AddEditEntrySheetTest.kt`: add Compose tests verifying the trigger card renders empty prompt when `feelingState == null`, displays `<State> · <Phrase>` + `<Cue>` and an inline Clear (`×`) button when set, and tapping Clear invokes `onFeelingStateChange(null)`.

- [ ] **Step 2: Run tests to verify they fail**

Run: `./gradlew :app:testDebugUnitTest --tests "com.empathie.energyaccounting.ui.DailyAccountViewModelTest" --tests "com.empathie.energyaccounting.ui.AddEditEntrySheetTest"`
Expected: FAIL (missing `feelingState` on `EntryDraftState` and `onFeelingStateChange`).

- [ ] **Step 3: Wire `DailyAccountViewModel`, `AddEditEntrySheet`, and `DailyAccountScreen`**

- In `DailyAccountViewModel.kt`: add `val feelingState: FeelingStateSelection? = null` to `EntryDraftState`, populate in `openEditEntrySheet`, add `fun onFeelingStateChange(selection: FeelingStateSelection?)`, pass `feelingState = draft.feelingState` when constructing `Entry` in `saveDraft()`. Leave `applyTemplate` and `recomputeTemplateModification` untouched regarding `feelingState`.
- In `AddEditEntrySheet.kt`: add `onFeelingStateChange: (FeelingStateSelection?) -> Unit` parameter, place the optional Feeling State trigger card right below `Situational note (optional)` and above `Time Slot` (using `MiniFeelingWheel`, muted state border tint when selected, inline 48dp Clear `IconButton`), and open `FeelingStatePickerSheet` when tapped.
- In `DailyAccountScreen.kt`: pass `onFeelingStateChange = viewModel::onFeelingStateChange` to `AddEditEntrySheet`; in `EntryRow`, when `entry.feelingState != null`, render a quiet compact chip (`Surface` pill with 7dp muted state dot + `formatFeelingStateCompact(context, state)`) alongside/below the `EnergyDimension` label (wrapping cleanly with `FlowRow` or a second compact line so narrow screens never clip).

- [ ] **Step 4: Run tests to verify they pass**

Run: `./gradlew :app:testDebugUnitTest --tests "com.empathie.energyaccounting.ui.DailyAccountViewModelTest" --tests "com.empathie.energyaccounting.ui.AddEditEntrySheetTest"`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/kotlin/com/empathie/energyaccounting/ui/daily/DailyAccountViewModel.kt \
  app/src/main/kotlin/com/empathie/energyaccounting/ui/daily/AddEditEntrySheet.kt \
  app/src/main/kotlin/com/empathie/energyaccounting/ui/daily/DailyAccountScreen.kt \
  app/src/test/kotlin/com/empathie/energyaccounting/ui/DailyAccountViewModelTest.kt \
  app/src/test/kotlin/com/empathie/energyaccounting/ui/AddEditEntrySheetTest.kt
git commit -m "feat: integrate FeelingState picker into AddEditEntrySheet and DailyAccountScreen"
```

---

### Task 8: Synthetic Demo Data & Full Verification

**Files:**
- Modify: `synthetic-data/generate_demo_backup.py`
- Modify: `synthetic-data/energy-accounting-demo-backup.json` (regenerated)

**Interfaces:**
- Consumes: `BackupSerializer` schema v4 and `FeelingStateCatalog` valid keys (Tasks 1 & 4).
- Produces: regenerated v4 demo backup with realistic mix of depth 1, 2, 3, and `null` feeling states, passing full unit test suite and debug APK build.

- [ ] **Step 1: Update `synthetic-data/generate_demo_backup.py` to schemaVersion 4 with representative feeling states**

- Bump `"schemaVersion": 4` in `synthetic-data/generate_demo_backup.py`.
- Attach realistic `feelingState` values (covering depth 1, 2, 3, e.g. `"overloaded/fullhead/foggy_slow"`, `"regulated/steady"`, `"masking/robot/robot_mode"`, `"disconnected/dunno"`) to ~40–50% of generated demo entries while keeping the rest `None`/`null` so demo screens showcase both tagged and untagged entries.
- Regenerate `synthetic-data/energy-accounting-demo-backup.json` by running `python3 synthetic-data/generate_demo_backup.py`.

- [ ] **Step 2: Run full unit test suite and debug APK assembly**

Run:
```bash
./gradlew :app:testDebugUnitTest :app:assembleDebug
```
Expected: All unit/Compose tests PASS (including `TranslationCatalogTest`, `ExportAndBackupTest`, `EnergyAccountingDaoTest`, and all new feeling-state tests) and debug APK builds cleanly.

- [ ] **Step 3: Run public-repo hygiene checks**

Run:
```bash
git diff --check
```
Verify no local absolute paths, no "Empathie" in user-facing copy, and no untracked scratch files.

- [ ] **Step 4: Commit**

```bash
git add synthetic-data/generate_demo_backup.py synthetic-data/energy-accounting-demo-backup.json
git commit -m "chore: update synthetic demo backup to v4 with sample feeling states"
```
