# Calculator data modes — implementation plan

## Goal

Provide three explicit data policies shared by every calculator (progression, buildings, research, Forticlad, troop training, equipment, and later calculators):

- **Manual**: only values entered or explicitly confirmed by the player may feed calculations. Automatic capture may be retained as an observation/history item, but must not replace active values.
- **Automatic**: validated capture data may update active values. Ambiguous, incomplete, low-confidence, or conflicting observations remain suggestions and never become confirmed inputs.
- **Mixed**: validated capture fills missing values; player edits/confirmations take precedence over later captures until the player explicitly resets or re-confirms that field.

Changing mode must never delete stored values, observations, or history.

## Current baseline

ProgressionPlayerProfile is already persisted per game profile through ProgressionProfileStore / DataStore. It currently stores levels and resourceStocks with a boolean confirmed, but does not store a mode, source/provenance, confidence, or a manual override marker. The profile codec currently requires schema version 1. OCR level observations are already merged as unconfirmed, and confirmed stocks are protected against uncertain observations. This is a useful foundation, but it does not yet implement a consistent policy across all calculators.

The wider app also stores a LocalGameProfileSnapshot in SharedPreferences. Calculator mode state must be attached to the player profile/snapshot identity, not to a process-global preference, so switching player profiles cannot leak settings or overrides.

## Proposed model

Introduce a serializable enum CalculatorDataMode with MANUAL, AUTOMATIC, and MIXED. Add a schema migration rather than changing the meaning of the existing confirmed flag.

Represent each active field with explicit provenance:

- MANUAL_ENTRY: typed by the player.
- MANUAL_CONFIRMATION: player explicitly accepted or corrected a suggestion.
- AUTOMATIC_VALIDATED: capture passed field-specific validation.
- AUTOMATIC_UNCERTAIN: retained as a suggestion only; never used in calculations.

Each value should carry its source timestamp and, when available, a bounded confidence score. Keep observations separately from active values so rejected/uncertain OCR does not erase a valid value. Use a stable field key (calculator/domain + item/resource ID), not display text.

## Single merge policy

Implement one pure, unit-tested resolver used by every calculator:

1. **Manual mode** — accept only manual entry or manual confirmation as active inputs. Capture observations are retained but inactive.
2. **Automatic mode** — accept validated automatic values and manual values; never promote uncertain observations. A conflicting same-time observation is unresolved, not arbitrarily selected.
3. **Mixed mode** — manual values/overrides win. A validated automatic value fills an unknown field. A later automatic value cannot replace a manual override until an explicit reset/re-confirm action.
4. Unknown or invalid values remain unknown; never substitute zero for missing data unless the calculator's domain explicitly defines zero.
5. Mode changes alter eligibility only. They do not delete data or history.

The resolver must be deterministic for equal timestamps and must not rely on locale-sensitive string normalization for stable IDs.

## Migration and compatibility

- Bump the progression profile schema and accept existing schema-1 JSON.
- Treat existing confirmed=true records as legacy manual-confirmed values unless reliable source metadata exists; do not silently reinterpret them as automatic.
- Treat existing confirmed=false records as observations/suggestions.
- Default migrated profiles to **Mixed** to preserve the current safe behavior: confirmed values remain authoritative, while unknown fields can be filled from validated captures only after the new validation rules are applied.
- Preserve corrupt/foreign-profile legacy JSON and keep the existing retryable migration behavior.
- Add equivalent backward-compatible fields to the broader player snapshot only if calculators outside progression need a shared setting; avoid duplicating two competing mode stores.

## UI and safety behavior

Initial progression integration exposes the three modes in the Progression Coach, persisted with that player's progression profile. The selector is horizontally scrollable and explains the behavior of each mode. Forticlad stock edits are stored as manual-entry observations with override priority in Mixed mode; capture values that are excluded by the current mode are described as unavailable/unvalidated rather than incorrectly all being called uncertain. The shared setting still needs to move to the canonical player-profile store before it can govern calculators outside progression; do not create a second independent setting. For each value, show whether it is manual, confirmed, or automatically captured, plus its last update time where useful. In Mixed mode, provide an explicit per-field reset action to allow automatic updates again. Confirmations must be reversible without deleting the observation history.

Do not label a value confirmed merely because OCR returned a high score. Validation must be field-specific (range, expected format, context, and conflict checks).

## Required tests before rollout

- All three modes: manual values, automatic validated values, uncertain observations, missing values.
- Mixed mode: manual override survives repeated later captures; reset allows a later validated capture to fill/replace it.
- Mode changes preserve values/history and do not silently promote uncertain data.
- Equal timestamps with conflicting values remain unresolved.
- Schema-1 migration preserves confirmed levels/stocks and unconfirmed observations.
- Two player profiles keep independent modes and overrides.
- Each calculator consumes the shared resolver rather than implementing its own precedence rules.

## Implementation order

1. Add model, schema migration, and pure resolver with focused unit tests.
2. Integrate progression/buildings and validate profile isolation. (Core model, migration, resolver, and progression stock/level reads are now implemented; targeted tests are written but not executed.)
3. Integrate research and Forticlad. (Forticlad inventory inputs now create append-only manual observations; Mixed mode preserves a manual override over later automatic captures. The ResearchPlanner remains a pure model with no connected calculator screen or player-stock input in the current app, so there is not yet a safe UI integration point.)
4. Integrate troop training, equipment, and remaining calculators. (The progression coach's troop-training resource projection already uses the mode-filtered stock view; standalone calculators still need review.) (Troop-training and building-cost calculations inside Progression Coach now consume mode-resolved stocks.)
5. Extend the mode selector/provenance/reset affordances to the canonical player-profile settings and remaining calculators. (A selector currently exists in the Progression Coach and is stored per progression profile.)
6. Run targeted unit tests first; run full Android tests and APK build once the implementation is integrated, not on every small commit.

This document is a living implementation plan. The first progression integration changes calculator inputs; other calculator families remain pending.

## Audit of remaining Android calculator screens (2026-12-09)

- **SvS preparation** is a standalone points estimator. Its quantity field is explicitly typed by the player for the selected scoring item; it does not read player-profile inventory, OCR captures, or progression stocks. The shared Manual/Automatic/Mixed policy therefore has no meaningful input to govern here yet. Keep the existing direct-entry workflow; revisit only if a future version links owned quantities to the canonical player profile.
- **Troop training** has a pure catalog calculator, while the connected Progression Coach resource projection already reads mode-resolved profile stocks. No separate Android troop-training screen or equipment calculator screen exists in the current Kotlin UI tree, so there is no second live input path to wire at this stage.
- **ResearchPlanner** remains a pure planning model with no connected Android screen and no player-inventory parameter. It should not be given a fabricated stock dependency merely to claim mode coverage.
- The current Android Kotlin UI tree contains only Progression Coach and SvS Preparation as calculator screens. The shared mode selector remains intentionally scoped to the progression profile until the broader canonical player-profile/account-isolation design is resolved.
- **Arsenal / hero equipment and development resource cards** are embedded in `LandsOfJailApp.kt`, not separate screens. Equipment EXP, magnets, potential coils, precision gears, robot core chips, hyperalloy, and satellite disks/coins are all direct-entry fields persisted in `development_tracker_<profileId>`. They currently have no OCR/capture write path, so their values are manual-only. The progression mode selector is not consulted by these cards; because no automatic source feeds them, there is currently no automatic/manual precedence conflict, but the selector does not govern these fields. Their preferences are profile-keyed, but remain part of the wider account-isolation review; do not migrate them into a second mode store before the canonical profile design is settled.
