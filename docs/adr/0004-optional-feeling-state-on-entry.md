---
status: accepted
---

# Optional Feeling State on Entry

Energy Accounting records an Entry's activity, optional Situational Note, Direction, Energy Value, and single Energy Dimension. A numeric slider plus a blank note field does not capture how a specific moment felt when someone is overloaded, shut down, masking, or experiencing alexithymia or reduced interoception.

We add an optional **Feeling State** to `Entry`, stored as a single nullable `feelingState` field in the canonical `"<stateId>"`, `"<stateId>/<phraseId>"`, or `"<stateId>/<phraseId>/<cueId>"` form. The 12-state, 5-phrases-per-state, 2-cues-per-phrase taxonomy lives in `FeelingStateCatalog` in `domain/model/`; stable lowercase snake_case IDs are persisted in Room and backups, while all user-facing labels live in `app/translations.json` so copy can change without migrating data.

## Decision

- **Orthogonal to Energy Dimension (ADR-0003).** Feeling State never replaces, mirrors, or modifies `EnergyDimension`, `Direction`, or `Energy Value`. Selecting a state must not change the Spend/Gain toggle, the slider, or the chosen dimension.
- **One Feeling State path per Entry.** An Entry has at most one selection, stopped at depth 1 (state), depth 2 (state + phrase), or depth 3 (state + phrase + cue). Multi-state tagging is not supported.
- **Excluded from Activity Templates.** Like a Situational Note, a Feeling State describes a specific logged moment, not a repeatable routine; applying a template preserves an Entry's existing Feeling State and templates do not store one.
- **Evolution without migrations.** `FeelingStateCatalog` accepts an alias map checked during parsing so a renamed or merged storage key can transparently resolve to its canonical replacement without a Room migration. Catalog items carry `isRetired` flags: retired states, phrases, and cues are hidden from the picker for new selections, while historical selections and backups remain valid and the picker keeps a selected retired item visible until changed or cleared. Parsing still accepts retired catalog items.
- **Graceful versus strict reads.** Database reads use `parseOrNull` so an unexpected stored value degrades to `null` without crashing the ledger. Backup restore validation uses `parseStrict` so a malformed or unknown key fails the restore before any write.
