# Android rebase plan — 2026-12-10

## Safe base

- Repository: `macmaxpayne7700-sketch/-Loj-3`
- New working branch: `android/rebuild-from-main`
- Branch created directly from `main` at `592b02bbe25cf575beaa6bb1983b6cbb95f3465`.
- `main` is not modified.
- Android workflow on this branch is now `workflow_dispatch` only. Pushes must not start APK builds automatically.

## Compatibility findings

The previous backup implementation cannot be copied unchanged onto this base.

### Current main data model

- Main app stores player profiles in SharedPreferences file `loj_assistant`.
- `player_profiles_v1` contains a serialized list of `SavedPlayerProfile` records.
- `active_profile_id` identifies the selected profile.
- `gorilla_damage_log_v1` is also persisted.
- A `SavedPlayerProfile` contains analyses, heroes, robots, resources, power, Forticlad progress and Gorilla damage history.
- Main's `ScreenshotAnalysis` includes robot data, and main's `PowerMetric` currently does not include the old branch's `niveauVip` field.
- Main does not define the old branch's `AllianceWorkspace` model.

### Previous backup implementation

The archive in `audit/amelioraciones-android` is tied to older preference files:
- `lands_of_jail_account_v1`
- `offline_routine`
- `account_backup_recovery_v1`

It also expects the old app's `AllianceWorkspace` and separate profile preference keys. It must not be copied as-is because it would miss the current multi-profile structure and could import incompatible data.

### Images

The current main app stores each analysis' `imageUriString` directly from the selected content URI. A migration archive must:
1. enumerate analyses in every saved profile;
2. verify that each referenced image can still be read;
3. include the image bytes in the ZIP with a hash-based name and strict size limits;
4. rewrite image references in the exported profile JSON;
5. restore image files into app-private storage on the destination device and rewrite their URIs before committing profile preferences;
6. abort before replacing existing profiles if any required image is unavailable or the archive is invalid.

### Routines

The main branch has a routine UI model, but the reviewed code currently initializes routine state in memory and no longer uses the old `offline_routine` SharedPreferences file. Do not claim that routine settings are transferable until their persistence contract is restored and tested on this branch.

## Porting order

1. Build a new archive implementation around `SavedPlayerProfile` and `player_profiles_v1`, not the legacy preference layout.
2. Add image export/import, manifest validation, hash checks, path traversal protection, bounded archive sizes and atomic preference replacement with a persistent recovery journal.
3. Preserve local authentication/session secrets and the selected-profile key safely; never put credentials in the archive.
4. Add unit tests for multi-profile round-trip, image restoration, invalid ZIPs, missing/unreadable images, checksums, rollback recovery and secret preservation.
5. Add explicit Export/Import controls to the current Android UI and refresh all Compose profile state only after a successful import.
6. Reintroduce persistent routine settings as a separate, tested part of the migration if desired.
7. Port cloud synchronization only after reviewing the current main authentication/backend architecture. Do not assume the previous branch's Supabase repository or database contract still applies.
8. Update the Android workflow to manual-only, run tests before a single release build, and preserve the Actions quota.

## Validation guardrails

- No APK build or GitHub Actions run has been launched for this branch.
- Do not merge this branch into `main` without explicit approval.
- Keep the old source phone and its existing app data intact until the new APK is installed on the tablet and the imported profile, heroes, robots, resources, progression, history and images are verified.
