# Optional Feeling State Check-in — Design

## Intent & Why

Energy Accounting currently captures an Entry's activity, optional free-text Situational Note, Time Slot, Direction (`Spend`/`Gain`) + 5–100 Energy Value slider, and a single Energy Dimension. When someone is overloaded, shut down, masked, or experiencing alexithymia or reduced interoception, a numeric slider alone does not express what is happening and a blank note field is hard to fill.

This feature adds an **optional Feeling State check-in** inside the Add/Edit Entry flow, modeled on a three-level plain-language state-and-emotion wheel:

1. **Core State** (12 states, each paired with a plain emotion subtitle — e.g. *Overloaded / overwhelmed*, *Disconnected / numb*)
2. **Everyday Experience Phrase** (5 lived plain-language phrases per state — e.g. *Head feels full*, *Too much noise or light*, *Don't know what I feel*)
3. **Concrete Body/Mind Cue** (2 short sensory/cognitive cues per phrase — e.g. *Foggy · slow*, *Stuck · nothing clicks*)

Users can recognize what fits them without inventing words from scratch, stop at any depth (1, 2, or 3), or skip the check-in altogether.

---

## Goals, Non-Goals & Anti-Goals

### Goals
- Let users attach an optional, structured **Feeling State** to any Entry at depth 1 (State), depth 2 (State + Phrase), or depth 3 (State + Phrase + Cue).
- Provide both a **12-wedge visual Wheel** (for quick spatial/color orientation) and an accessible **List & Search** view + one-tap **"Not sure" / "Non lo so"** shortcut (for TalkBack, large font scaling, and recognizing a phrase before knowing its category).
- Keep the check-in fully bilingual (English and Italian) via `app/translations.json` so previously logged entries switch language cleanly when the user changes app language.
- Surface logged states quietly on the Daily Account ledger, Insights (when present), CSV export, Practitioner PDF report, and JSON backups.

### Non-Goals
- Do **not** attach Feeling States to `ActivityTemplate`s. Like `Situational Note`, a template models a repeatable routine while a Feeling State captures how a specific moment felt.
- Do **not** couple Feeling State to `Direction`, `Energy Value`, or `Energy Dimension`. Selecting a state must never silently overwrite the slider, switch Spend/Gain, or change the chosen Energy Dimension (e.g., *Activated · Deep in focus* may still be a `Spend`, and *Shutdown* may still be a `Gain` during rest).
- Do **not** add somatic movement prompts or coaching exercises (explicitly excluded during brainstorming).
- Do **not** support user-defined custom feeling states or multi-state tagging per Entry in v1.
- Do **not** add interactive feeling-state filtering to Insights in v1 (avoid competing with the existing dimension filter).

### Anti-Goals
- **Never slow down fast logging:** One-tap Pinned Template → Save must remain unchanged; Feeling State is always optional.
- **Never cram 120 rotated labels onto a phone wheel:** A literal A4 three-ring radial chart is illegible on 360dp screens, breaks 48dp touch targets, and adds visual overload to an already overloaded user.
- **Never copy copyrighted third-party wheel text into this public repository.**
- **Never use alarm red or saturated neon hues:** State colors must stay muted and calm across both Warm Light and Dark `EmpathieTheme` palettes, and state must never be conveyed by color alone.

---

## Constraints

- **Stack & dependencies:** Kotlin 2.1, Jetpack Compose Material 3, Room 2.7, Kotlin serialization. Zero new third-party dependencies, zero network/analytics.
- **Single Energy Dimension (ADR-0003):** `Entry` keeps exactly one `EnergyDimension`. Feeling State is an orthogonal optional field, never a second dimension.
- **Single-file i18n (`app/translations.json`):** Every user-facing string (UI copy and all catalog labels) lives in `app/translations.json` with both `"en"` and `"it"` entries, regenerated with `./gradlew :app:syncTranslations` and validated by `TranslationCatalogTest`.
- **Public copy rule:** User-visible name remains **Energy Accounting** (never "Empathie" in user-facing copy).
- **Non-destructive Room migration:** Schema v3 → v4 requires an explicit `Migration(3, 4)` and migration tests; never use destructive migration in release.
- **Backward-compatible backups:** `BackupSerializer` moves from `schemaVersion` 3 → 4 while continuing to restore v1, v2, and v3 backups cleanly (both Replace and Merge).
- **Context-free exports:** `CsvExporter` and `PractitionerPdfGenerator` stay pure-JVM testable with no Android `Context` dependency.
- **Accessibility & system UI:** 48dp minimum touch targets, TalkBack semantics/content descriptions on the wheel and all icon actions, no color-only state, optional haptics via `LocalAppHaptics`, edge-to-edge safe insets, and predictive back support.
- **Isolated device testing:** Mutable instrumentation runs only on an emulator or the `isolatedTest` (`.uitest`) app ID, never against a personal install.

---

## Design Decisions

### 1. Domain Model & Catalog

#### Domain Vocabulary (`GLOSSARY.md` + `docs/adr/0004-optional-feeling-state-on-entry.md`)
- Introduce **Feeling State** (*Stato emotivo* / *Come stai adesso*) in `GLOSSARY.md` as an optional, structured three-level self-description (`Core State` → `Experience Phrase` → `Concrete Cue`) attached to an individual Entry.
- Record the orthogonality to `EnergyDimension`, single-selection rule, and template exclusion in `docs/adr/0004-optional-feeling-state-on-entry.md`.

#### Value Object & Storage Format
- Add `FeelingStateSelection(val stateId: String, val phraseId: String? = null, val cueId: String? = null)` in `domain/model/`.
  - Constructor enforces: `stateId` is non-blank; `cueId != null` requires `phraseId != null`.
  - Canonical serialized form (`toStorageKey()`):
    - Depth 1: `"<stateId>"` (e.g. `"overloaded"`)
    - Depth 2: `"<stateId>/<phraseId>"` (e.g. `"overloaded/fullhead"`)
    - Depth 3: `"<stateId>/<phraseId>/<cueId>"` (e.g. `"overloaded/fullhead/foggy_slow"`)
- Add nullable `val feelingState: FeelingStateSelection? = null` to `Entry` (preserving `equals`, `hashCode`, `copy`, `toString`).
- `FeelingStateCatalog` (pure Kotlin object in `domain/model/`) defines the ordered list of 12 `FeelingStateSpec` items, each containing:
  - Stable `id: String`
  - Resource/translation keys for `name` and `emotionSubtitle`
  - Muted Warm Light and Dark `Color` pair (defined in `ui/theme/Color.kt`, never bright red)
  - 5 `FeelingPhraseSpec` children (stable `id`, translation key, and 2 `FeelingCueSpec` children with stable `id` and translation key)
  - Optional `val isRetired: Boolean = false` flag on `FeelingStateSpec`, `FeelingPhraseSpec`, and `FeelingCueSpec` (defaults to `false` for all v1 items) so future releases can hide retired items from the picker for new entries while keeping historical entries and backups readable and valid (matching `visibleDimensions` for archived `EnergyDimension`s).
- `FeelingStateCatalog` also supports a lightweight `aliases: Map<String, String>` (initially empty in v1) checked during parsing so any future renamed/merged storage key transparently resolves to its canonical replacement ID on read and backup restore without a Room migration.
- `FeelingStateCatalog.parse(raw: String?): FeelingStateSelection?`:
  - Returns `null` for `null` or blank strings.
  - Resolves any matching entry in `aliases` first, then validates format (1–3 slash-separated non-empty segments) and membership in the catalog (each child must belong to its parent, including retired items so historical data stays valid). Invalid inputs return `null` from `parseOrNull` and throw `IllegalArgumentException` from `parseStrict` (used by `BackupSerializer.validate`).
- Picker visibility rule: when adding a new entry, the picker shows only non-retired states/phrases/cues; when editing an entry whose saved selection points to a retired item, that item remains visible as selected until changed or cleared.
- **Designer call (copyright-safe original wording):** Because this repository is public, the 12 states × 5 phrases × 2 cues use original bilingual EN/IT plain-language copy inspired by the three-level state/emotion wheel structure rather than copying copyrighted third-party phrases verbatim. Because every label lives in `app/translations.json` keyed by stable IDs, copy can be refined later without touching stored data.

#### The 12 Core States (wheel clockwise order from 12 o'clock)

| # | `stateId` | EN (`name` / `emotion`) | IT (`name` / `emotion`) | Light hex | Dark hex |
|---|---|---|---|---|---|
| 1 | `regulated` | Regulated / calm | Regolato / calmo | `#5D917B` | `#5EC2A6` |
| 2 | `activated` | Activated / energized | Attivato / carico | `#C49A3A` | `#E0BA60` |
| 3 | `overloaded` | Overloaded / overwhelmed | Sovraccarico / sopraffatto | `#CC7E47` | `#E29B61` |
| 4 | `dysregulated` | Dysregulated / angry | Disregolato / arrabbiato | `#B85A4A` | `#D97C6C` |
| 5 | `shutdown` | Shutdown / drained | Shutdown / svuotato | `#5B82A6` | `#7DA6CC` |
| 6 | `disconnected` | Disconnected / numb | Disconnesso / intontito | `#6B8FA3` | `#8FB3C7` |
| 7 | `alert` | On High Alert / anxious | In allerta / impaurito | `#A3727A` | `#C4929A` |
| 8 | `scattered` | Scattered / confused | Frammentato / confuso | `#A88B5A` | `#C9AC7A` |
| 9 | `masking` | Masking / performing | Masking / in recita | `#7E77A6` | `#A29BCC` |
| 10 | `frozen` | Frozen / stuck | Congelato / bloccato | `#54858A` | `#76A8AD` |
| 11 | `fawning` | Over-adapting / guilty | Compiacente / in colpa | `#9B8370` | `#BDA490` |
| 12 | `shame` | Self-critical / ashamed | Vergogna / inadeguato | `#8F5E72` | `#B58296` |

Each state contains 5 everyday lived phrases and 2 concrete cues per phrase (204 catalog keys total in `app/translations.json`), specified in full in **Appendix A** below. Stable IDs (`stateId`, `phraseId`, `cueId`) are persisted in Room and v4 JSON backups; localized display strings in `app/translations.json` can be refined at any time without a migration, and future renames/retirements are supported via `aliases` and `isRetired` without breaking historical entries or backups. The `"Not sure"` / `"Non lo so"` shortcut resolves to `disconnected/dunno` (*Disconnected → Don't know what I feel* / *Disconnesso → Non so cosa provo*).

---

### 2. Entry Sheet & Picker UX

#### Inside `AddEditEntrySheet`
- Add `val feelingState: FeelingStateSelection? = null` to `EntryDraftState` (included automatically in `draftHasUnsavedChanges` equality check; never modified by `applyTemplate` or `recomputeTemplateModification`).
- Place an optional **Feeling State** section right below `Situational note (optional)` and above `Time Slot` (keeping the Energy Direction + Value slider + Energy Dimension flow intact):
  - **Empty state:** A single calm raised surface card showing a compact 12-segment muted ring icon, title *"Explore how this feels"* / *"Esplora come ti senti"*, and subtitle *"Plain-language phrases when words are hard"* / *"Frasi semplici quando mancano le parole"*.
  - **Selected state:** Border tinted with the selected state's muted hue, mini-ring highlighting that segment, primary line showing `<State> · <Phrase>` (or `<State> (<Emotion>)` at depth 1), secondary line showing `<Cue>` (at depth 3) or `<Emotion>` (at depth 2), plus an accessible clear (`×`) icon button (48dp target, `clear_feeling_state` content description).
  - Tapping the card opens the **Feeling State Picker** modal bottom sheet (`ModalBottomSheet`, `skipPartiallyExpanded = true`).

#### Feeling State Picker Bottom Sheet
- **Header:** Title *"How are you right now?"* / *"Come stai adesso?"* and close button.
- **Sticky footer (always visible, never scrolled off-screen):**
  - Secondary button: *Clear* / *Rimuovi* (shown/enabled whenever either the entry draft or the local picker has a selection; **designer call:** tapping *Clear* immediately commits `null` to `EntryDraftState.feelingState` and closes the picker so editing an existing state never hits a dead-end. Switching to a different state inside the picker is done by tapping another wedge or `‹ All states` in List view).
  - Primary button: *Use: `<short summary>`* / *Usa: `<short summary>`* (enabled as soon as any Level-1 state is picked, confirming depth 1, 2, or 3 and returning to `AddEditEntrySheet`).
- **Scrollable content area:**
  1. **Mode toggle:** Two-segment switcher between **Wheel** (*Ruota*) and **List & Search** (*Elenco e ricerca*). Default is **Wheel**; if system font scale ≥ 1.3× or TalkBack is active, users can switch in one tap (builder may also default to List when screen reader is active).
  2. **Search + "Not sure" row:**
     - Single-line search field filtering across all localized state names, emotion subtitles, phrases, and cues (case-insensitive, diacritic-tolerant). When non-empty, replaces the wheel/grid with a flat list of matching phrases tagged with their state color dot and state name. Selecting a search result sets that `stateId` + `phraseId`, clears search, and shows its optional cues so the user can either add a cue or tap **Use**.
     - Compact **"Not sure"** / **"Non lo so"** button right beside search: immediately selects `disconnected/dunno` so users experiencing alexithymia can log that in two taps total (Not sure → Use).
  3. **Wheel view:**
     - One-ring 12-wedge interactive Compose `Canvas` donut centered at top (~240–260dp diameter, scales cleanly to narrow screens).
     - Center disc shows *"how are you right now?"* when unselected, or the active `<State>` + `<Emotion>` when a wedge is selected.
     - Tapping a wedge selects that `stateId` (clears prior phrase/cue if switching states), triggers `haptics.tick()`, emphasizes the active wedge, softens inactive wedges, and reveals the **Level-2 phrases** directly beneath the wheel.
     - Accessibility: expose each of the 12 wedges as a clear semantic node (or paired accessible state chips / semantics) so TalkBack users can traverse and activate all states without geometric guesswork.
  4. **List & Search view:**
     - When no state is selected: 2-column grid of the 12 state cards (color dot + `<State>` + `<Emotion>`, ≥ 48dp height).
     - When a state is selected: breadcrumb row (`‹ All states` + active state pill) followed by its 5 Level-2 phrases.
  5. **Level-2 Phrases & Level-3 Cues (shared by both views):**
     - Full-width selectable cards for the 5 phrases, labeled with a gentle hint (*"Pick a phrase, or stop here"* / *"Scegli una frase, oppure fermati qui"*).
     - Tapping a phrase selects it (tapping the active phrase again deselects back to depth 1) and expands its 2 optional **Level-3 cue pills** directly inline beneath it. Tapping a cue toggles depth 3 on/off.
- **Draft safety:** Tapping Close / system Back inside the picker cancels edits made inside the picker and leaves `EntryDraftState.feelingState` as it was before opening the picker.

---

### 3. Daily Account, Insights & Exports

#### Daily Account (`DailyAccountScreen`)
- In `EntryRow`, when `entry.feelingState != null`, render a quiet compact chip right next to (wrapping cleanly if needed) or immediately under the `EnergyDimension` label:
  - Small muted state color dot + localized `<State>` (depth 1) or `<State> · <Phrase>` (depth 2–3).
  - **Designer call:** Keep `EntryRow` scannable by showing up to depth 2 (`State · Phrase`) on the ledger card; depth 3 (`Cue`) remains visible when tapping the entry to edit, and is included in CSV and Practitioner PDF exports.
- Drag-and-drop moves and accessible slot-move actions must preserve `feelingState` untouched.

#### Insights (`InsightsScreen` & `InsightsCalculator`)
- **Designer call (included in v1):** Add `val byFeelingState: List<FeelingStateSummary> = emptyList()` and `val totalEntriesCount: Int = 0` / `val taggedFeelingStateCount: Int = 0` (or equivalent count fields) to `PeriodInsights`, where `FeelingStateSummary` holds `stateId: String`, `entryCount: Int`, `sharePercent: Int`, `totalSpend: Int`, and `totalGain: Int`.
- **Designer call (`sharePercent` denominator):** `sharePercent` is calculated against `taggedFeelingStateCount` (`entryCount * 100.0 / taggedFeelingStateCount`, rounded), so percentages across logged states sum to ~100% just like Spend/Gain by dimension. To keep the sample size clear when only some entries have a state, the **Frequent states** card shows a quiet subtitle: `"<tagged> of <total> entries"` / `"<tagged> voci su <total>"`.
- `InsightsCalculator.calculate` groups `inRange` entries with non-null `feelingState` by top-level `stateId`, ordered by `entryCount` descending (tie-broken by catalog order).
- In `InsightsScreen`:
  - Render a quiet **Frequent states** (*Stati frequenti*) `SectionCard` after **By time slot**, **only when `insights.byFeelingState.isNotEmpty()`** (zero visual footprint if the user never logs states).
  - Each row shows the state's muted color dot, localized state name, count + share % (`"5 · 42%"`), and a calm proportional bar in that state's muted hue.
  - In the dimension-filtered entry list (when a dimension filter is active), append the localized `State` / `State · Phrase` softly to the entry's metadata line when present.

#### Room Persistence (v3 → v4)
- `EntryEntity`: add `@ColumnInfo(defaultValue = "NULL") val feelingState: String? = null` (or nullable `val feelingState: String? = null`).
- `EnergyAccountingDatabase`: bump `version = 4` and register `MIGRATION_3_4`:
  ```sql
  ALTER TABLE `entries` ADD COLUMN `feelingState` TEXT
  ```
- Register `MIGRATION_3_4` in `DatabaseProvider` alongside `MIGRATION_1_2` and `MIGRATION_2_3`.
- Update `EnergyAccountingRepository` mapping between `EntryEntity` and `Entry` (preserving `feelingState` across save, edit, and `moveEntry`).

#### JSON Backup & Restore (`BackupSerializer`)
- Bump `CURRENT_SCHEMA_VERSION = 4`.
- Add `val feelingState: String? = null` to `EntryRecord`.
- `decodePayload` accepts versions `1`, `2`, `3`, and `4` (v1–v3 backups omit `feelingState`, deserializing to `null`).
- `validate` checks that any non-null `EntryRecord.feelingState` passes `FeelingStateCatalog.parseStrict(...)`.
- Include `feelingState.orEmpty()` in `EntryEntity.naturalKey()` for Merge deduplication so an entry with a newly added feeling state is recognized cleanly without corrupting existing v1–v3 restore tests (verify existing merge tests still pass as expected).

#### CSV Export (`CsvExporter`)
- Append `"Feeling State"` as the 8th column in `HEADER` (after `"Dimension"`, so existing columns 1–7 never shift).
- Add an optional `feelingStateLabel: (FeelingStateSelection) -> String = { it.toStorageKey() }` parameter to `exportEntries` so JVM tests remain Context-free while the Android caller formats localized `"State · Phrase · Cue"` (only the selected levels, joined by `" · "`). Empty string when `entry.feelingState == null`.

#### Practitioner PDF (`PractitionerPdfGenerator` & `PdfLabels`)
- Add `val feelingStateLabel: (FeelingStateSelection) -> String = { it.toStorageKey() }` (or a `Map<String, String>` resolver backed by `FeelingStateCatalog` + string resources in `PdfLabels.from(context)` and English defaults in `PdfLabels.english`) to `PdfLabels`.
- In the entry table's Activity cell, when `entry.feelingState != null`, render the localized state on its own subtle line beneath the activity/note (e.g. `"[Overloaded · Head feels full · Foggy · slow]"` or `"State: Overloaded · Head feels full"` using a localized label), keeping the 4-column A4 table geometry untouched.
- Optionally include a brief **Frequent states** bullet section at the end of the PDF summary when `insights.byFeelingState.isNotEmpty()`.

---

## Designer Calls Summary

These choices were made to deliver a cohesive v1 and can be adjusted before planning if desired:
1. **Original bilingual catalog copy** in `app/translations.json` (copyright-safe for this public repo; full v1 table with frozen IDs in **Appendix A**).
2. **One Feeling State path per Entry** (depth 1, 2, or 3), not multi-state tagging.
3. **Depth 1–2 shown on `EntryRow`**, full depth 1–3 shown in Editor, CSV, and Practitioner PDF.
4. **Picker `Clear` button commits `null` and closes the picker**, while Close (`×`) / system Back cancels uncommitted picker edits without touching the draft.
5. **Quiet "Frequent states" card in Insights** included in v1 (hidden when no states are logged), with `sharePercent` computed over state-tagged entries and a `"<tagged> of <total> entries"` subtitle for context.
6. **Single `feelingState` TEXT column** (`"state/phrase/cue"`) rather than three separate nullable columns, keeping Room migration and backup schema minimal and atomic.

---

## Left to the Builder

- Exact Compose Canvas geometry, arc padding, label truncation/wrapping inside wedges, and subtle selection animation curves.
- Exact TalkBack focus traversal implementation for the Wheel (e.g. custom `Modifier.semantics` virtual nodes or paired accessible controls; must pass accessibility verification).
- Exact translation key naming convention inside `app/translations.json` (so long as all keys have both `"en"` and `"it"` and `TranslationCatalogTest` passes).
- Updating `synthetic-data/generate_demo_backup.py` and `energy-accounting-demo-backup.json` with a few realistic feeling-state examples for demo/screenshot parity.
- Unit, migration, backup, export, and Compose UI test structure covering every new behavior.

---

## Appendix A: Complete v1 Bilingual Feeling State Catalog

Storage keys follow `"<stateId>"`, `"<stateId>/<phraseId>"`, or `"<stateId>/<phraseId>/<cueId>"`. All IDs are lowercase ASCII snake_case and frozen once shipped; all display labels live in `app/translations.json`.

### 1. `regulated` — Regulated (*calm*) / Regolato (*calmo*)
| `phraseId` | EN Phrase | IT Phrase | `cueId` | EN Cue | IT Cue |
|---|---|---|---|---|---|
| `steady` | Steady & grounded | Stabile e radicato | `calm_present` | Calm · present | Calmo · presente |
| | | | `safe_solid` | Safe · solid | Al sicuro · solido |
| `open` | Open to others | Aperto agli altri | `warm_reachable` | Warm · reachable | Disponibile · caldo |
| | | | `at_ease` | At ease | A mio agio |
| `clear` | Clear-headed | Mente lucida | `focused_awake` | Focused · awake | Concentrato · sveglio |
| | | | `easy_thinking` | Easy thinking | Pensiero fluido |
| `capable` | Able to handle things | Capace di gestire | `ready_steady` | Ready · steady | Pronto · reattivo |
| | | | `can_do` | I can do this | Ce la faccio |
| `rested` | Rested & enough | Riposato e soddisfatto | `content_rested` | Content · rested | Abbastanza bene |
| | | | `full_enough` | Full enough | Energia piena |

### 2. `activated` — Activated (*energized*) / Attivato (*carico*)
| `phraseId` | EN Phrase | IT Phrase | `cueId` | EN Cue | IT Cue |
|---|---|---|---|---|---|
| `focus` | Deep in focus | Immerso nel focus | `locked_in` | Locked in · absorbed | Dentro · assorbito |
| | | | `no_clock` | Lost track of time | Perso senza orologio |
| `interest` | Pulled by interest | Trascinato dall'interesse | `high_momentum` | High momentum | Pieno di slancio |
| | | | `hard_to_stop` | Hard to stop | Fatico a staccarmi |
| `updown` | Up and down | Alti e bassi | `fast_unstoppable` | Fast · unstoppable | Veloce · inarrestabile |
| | | | `sudden_drop` | Sudden drop | Crollo improvviso |
| `stim` | Need to move or stim | Bisogno di muovermi | `restless_buzzing` | Restless · buzzing | Irrequieto · fremente |
| | | | `need_outlet` | Need an outlet | Devo scaricare |
| `wired` | Too wired to slow down | Troppo acceso | `keyed_up` | Keyed up · bright | Eccitato · su di giri |
| | | | `off_balance` | Off balance | Sbilanciato |

### 3. `overloaded` — Overloaded (*overwhelmed*) / Sovraccarico (*sopraffatto*)
| `phraseId` | EN Phrase | IT Phrase | `cueId` | EN Cue | IT Cue |
|---|---|---|---|---|---|
| `sensory` | Too much noise or light | Troppo rumore o luce | `on_edge` | On edge · prickly | Nervoso · pelle sensibile |
| | | | `need_to_leave` | Hurts · need to leave | Fa male · devo uscire |
| `fullhead` | Head feels full | Testa troppo piena | `foggy_slow` | Foggy · slow | Nebbia · lento |
| | | | `stuck_blank` | Stuck · nothing clicks | Bloccato · non parte niente |
| `switchoff` | Can't switch off | Non riesco a staccare | `one_more_minute` | Just one more minute | Ancora un minuto |
| | | | `stuck_transition` | Stuck transitioning | Bloccato sul cambio |
| `people` | Too many people | Troppe persone attorno | `need_quiet` | Need quiet now | Bisogno di silenzio |
| | | | `done_talking` | Done talking | Ho già dato tutto |
| `notime` | Running out of time | Senza più tempo | `rushed_behind` | Rushed · behind | Di fretta · indietro |
| | | | `panicked_squeezed` | Panicked · squeezed | In affanno |

### 4. `dysregulated` — Dysregulated (*angry*) / Disregolato (*arrabbiato*)
| `phraseId` | EN Phrase | IT Phrase | `cueId` | EN Cue | IT Cue |
|---|---|---|---|---|---|
| `unfair` | Feels deeply unfair | È profondamente ingiusto | `too_unfair` | Too unfair | Troppo ingiusto |
| | | | `cant_let_go` | Can't let it go | Non riesco a lasciar andare |
| `meltdown` | About to boil over | Sul punto di esplodere | `losing_control` | Losing control · shaking | Perdo il controllo |
| | | | `bursting_out` | Bursting out | Fuori misura |
| `allatonce` | Everything at once | Tutto insieme addosso | `wobbly_too_much` | Wobbly · too much | Traballante · troppo |
| | | | `drowning` | Drowning all at once | Soffocato in un colpo |
| `snappy` | Snappy & short-fused | Scattoso, poca pazienza | `short_patience` | Short patience | Reagisco di scatto |
| | | | `regret_after` | Regret right after | Dispiaciuto subito dopo |
| `wrong` | Something feels wrong | Qualcosa non torna | `irritated_stuck` | Irritated · stuck on it | Infastidito · fisso lì |
| | | | `cant_unsee` | Can't unsee it | Non posso ignorarlo |

### 5. `shutdown` — Shutdown (*drained*) / Shutdown (*svuotato*)
| `phraseId` | EN Phrase | IT Phrase | `cueId` | EN Cue | IT Cue |
|---|---|---|---|---|---|
| `spent` | Completely spent | Completamente a terra | `running_out` | Slow · running out | Lento · in riserva |
| | | | `offline` | Offline · nothing left | Offline · niente più |
| `empty` | Empty inside | Vuoto dentro | `flat_gray` | Flat · gray | Piatto · grigio |
| | | | `feel_nothing` | Feel nothing | Non sento nulla |
| `pointless` | Nothing feels worth it | Niente ha senso ora | `low_why_bother` | Low · why bother | Giù · perché provarci |
| | | | `giving_up` | Giving up | Mi arrendo |
| `space` | Need to disappear | Bisogno di sparire | `need_space` | Quiet · need space | Silenzioso · serve spazio |
| | | | `leave_me_be` | Hidden · leave me be | Nascosto · non cercarmi |
| `cant` | Just can't right now | Non ce la faccio ora | `not_now` | Not now · can't | Non adesso · non posso |
| | | | `body_says_no` | Body says no | Il corpo dice no |

### 6. `disconnected` — Disconnected (*numb*) / Disconnesso (*intontito*)
| `phraseId` | EN Phrase | IT Phrase | `cueId` | EN Cue | IT Cue |
|---|---|---|---|---|---|
| `dunno` | Don't know what I feel | Non so cosa provo | `no_words` | No words for it | Non trovo le parole |
| | | | `unsure_blank` | Unsure · blank | Confuso · vuoto |
| `delayed` | Feelings arrive late | Le emozioni arrivano dopo | `takes_time` | Takes time to register | Ci metto tempo a capire |
| | | | `hits_later` | Hits hours later | Mi colpisce più tardi |
| `floating` | Not really here | Non sono davvero qui | `far_watching` | Far away · watching | Lontano · osservo |
| | | | `floating_away` | Floating | Come se fluttuassi |
| `body` | Can't read my body | Non capisco il mio corpo | `hungry_tired` | Hungry? Tired? No idea | Fame? Stanchezza? Boh |
| | | | `guessing` | Guessing | Incerto · tiro a indovinare |
| `flat` | Flat & muted | Spento e intorpidito | `numb_muffled` | Numb · muffled | Apatico · ovattato |
| | | | `gray_flat` | Gray · flat | Grigio · piatto |

### 7. `alert` — On High Alert (*anxious*) / In allerta (*impaurito*)
| `phraseId` | EN Phrase | IT Phrase | `cueId` | EN Cue | IT Cue |
|---|---|---|---|---|---|
| `scan` | Scanning everything | Controllo ogni dettaglio | `danger_everywhere` | Danger everywhere | Pericolo ovunque |
| | | | `reading_faces` | Reading every face | Leggo ogni viso |
| `predict` | Need to know what's next | Bisogno di sapere prima | `worst_case` | Worst-case loop | Scenario peggiore |
| | | | `need_plan` | Restless without a plan | Irrequieto senza piano |
| `wired` | Can't wind down | Non riesco a spegnermi | `always_on` | Agitated · always on | Agitato · sempre acceso |
| | | | `raw_nerves` | Raw nerves | Nervi a fior di pelle |
| `bracing` | Bracing for impact | In attesa di un colpo | `guarded_watching` | Guarded · watching | Cauto · sto guardando |
| | | | `full_alarm` | Full alarm | Allarme continuo |
| `hurt` | That really stung | Mi ha ferito molto | `hit_hard` | Hit hard · aching | Colpito · fa male |
| | | | `shaken` | Shaken | Sfinito dallo shock |

### 8. `scattered` — Scattered (*confused*) / Frammentato (*confuso*)
| `phraseId` | EN Phrase | IT Phrase | `cueId` | EN Cue | IT Cue |
|---|---|---|---|---|---|
| `lost` | Lost track of myself | Mi sento perso | `adrift` | Adrift | Alla deriva |
| | | | `where_was_i` | Where was I? | Dove ero rimasto? |
| `who` | Unsure who I am today | Non mi riconosco oggi | `no_anchor` | No anchor | Senza punti fermi |
| | | | `unsteady` | Unsteady | Instabile · incerto |
| `jump` | Jumping between tasks | Salto da una cosa all'altra | `no_thread` | No thread · everywhere | Senza filo conduttore |
| | | | `restless_scattered` | Restless · scattered | Irrequieto · sparso |
| `start` | Can't get started | Non riesco a iniziare | `step_zero` | Stuck at step zero | Bloccato all'avvio |
| | | | `what_first` | What comes first? | Cosa faccio prima? |
| `tabs` | Too many open tabs | Troppe schede aperte | `crowded_head` | Crowded head | Testa affollata |
| | | | `crashing` | Confused · crashing | Confuso · sto crollando |

### 9. `masking` — Masking (*performing*) / Masking (*in recita*)
| `phraseId` | EN Phrase | IT Phrase | `cueId` | EN Cue | IT Cue |
|---|---|---|---|---|---|
| `hold` | Holding it together | Tengo duro a forza | `cant_drop` | Can't drop the act | Non posso mollare |
| | | | `pushing_through` | Pushing through · tired | Resisto · sfinito |
| `versions` | Switching versions of me | Cambio versione di me | `shaping_room` | Shaping to the room | Mi adatto al contesto |
| | | | `who_am_i` | Who am I really? | Chi sono davvero? |
| `hide` | Hiding parts of myself | Nascondo parti di me | `under_cover` | Under cover | Copertura attiva |
| | | | `erasing_self` | Erasing myself | Mi cancello |
| `copy` | Mirroring everyone else | Copio gli altri | `blend_in` | Copying to blend in | A specchio |
| | | | `nothing_left` | Nothing left of me | Mi integro a forza |
| `robot` | On autopilot | In modalità recita | `robot_mode` | Robot mode · tired | Pilota automatico |
| | | | `performing_tense` | Performing · tense | Stanco · sull'attenti |

### 10. `frozen` — Frozen (*stuck*) / Congelato (*bloccato*)
| `phraseId` | EN Phrase | IT Phrase | `cueId` | EN Cue | IT Cue |
|---|---|---|---|---|---|
| `stopped` | Everything stopped | Si è fermato tutto | `full_pause` | Full pause | Spento · arresto |
| | | | `powered_down` | Powered down | In pausa forzata |
| `body` | Body won't move | Il corpo non risponde | `glued_heavy` | Glued · heavy | Incollato · pesante |
| | | | `hard_to_move` | Hard to lift a finger | Difficile muovermi |
| `mute` | Can't speak | Non riesco a parlare | `slow_words` | Slow words | Parole lente |
| | | | `non_verbal` | Non-verbal right now | Senza voce |
| `choose` | Can't choose | Non riesco a scegliere | `no_right_option` | No option feels right | Nessuna scelta convince |
| | | | `paralyzed` | Paralyzed | Troppo incerto |
| `firststep` | Stuck on step one | Bloccato sul primo passo | `slow_react` | Slow to react | Lento a reagire |
| | | | `cant_initiate` | Can't initiate | Non riesco a partire |

### 11. `fawning` — Over-adapting (*guilty*) / Compiacente (*in colpa*)
| `phraseId` | EN Phrase | IT Phrase | `cueId` | EN Cue | IT Cue |
|---|---|---|---|---|---|
| `role` | Becoming what's needed | Divento ciò che serve | `lost_in_role` | Lost in the role | Perso nel ruolo |
| | | | `bending_fit` | Bending to fit | Mi adatto a tutto |
| `conflict` | Avoiding any friction | Evito ogni conflitto | `peace_any_cost` | Peace at any cost | Pace a ogni costo |
| | | | `smoothing_over` | Smoothing over | Appiano tutto |
| `toomuch` | Giving too much | Faccio troppo per gli altri | `till_empty` | Giving till empty | Do finché mi svuoto |
| | | | `eager_help` | Eager to help | Sempre disponibile |
| `small` | Making myself small | Mi rimpicciolisco | `no_needs` | No needs allowed | Nessun bisogno |
| | | | `stay_invisible` | Trying to stay invisible | Cerco di essere invisibile |
| `no` | Can't say no | Non riesco a dire di no | `trapped` | Trapped | Intrappolato |
| | | | `auto_yes` | Agreeing automatically | Dico sì per abitudine |

### 12. `shame` — Self-critical (*ashamed*) / Vergogna (*inadeguato*)
| `phraseId` | EN Phrase | IT Phrase | `cueId` | EN Cue | IT Cue |
|---|---|---|---|---|---|
| `ruined` | Feel like I ruined it | Sento di aver rovinato tutto | `cant_forgive` | Can't forgive myself | Non mi perdono |
| | | | `trying_fix` | Trying to fix it | Cerco di riparare |
| `seen` | Afraid to be seen | Paura che se ne accorgano | `on_guard` | On guard | In guardia |
| | | | `what_if_knew` | What if they knew | Se lo sapessero... |
| `normal` | Feel I should cope better | Dovrei reggere meglio | `blaming_brain` | Blaming my brain | Ce l'ho con me |
| | | | `why_cant_i` | Why can't I? | Perché io? |
| `time` | Grieving lost time | Senso di tempo perso | `sad_past` | Sad about the past | Triste per il passato |
| | | | `regret` | Regret | Rimorso |
| `toomuch` | Feel like too much | Sento di essere troppo | `broken_wrong` | Broken · wrong | Sbagliato · rotto |
| | | | `embarrassed` | Embarrassed | Imbarazzo |
