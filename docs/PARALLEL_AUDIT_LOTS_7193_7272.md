# Lots 7193–7272 — Coach progression local lifecycle and Android notification permission

Date: 2026-12-17  
Repository: `macmaxpayne7700-sketch/-Loj-3`  
Branch: `android/rebuild-from-main`

## Scope inspected
- `android/app/src/main/java/com/landsofjail/assistant/ui/ProgressionCoachScreen.kt`
- `android/app/src/main/java/com/landsofjail/assistant/data/ProgressionProfileMigration.kt`
- `android/app/src/main/java/com/landsofjail/assistant/MainActivity.kt`
- `android/app/src/main/AndroidManifest.xml`
- Related existing navigation and migration code paths.

## Findings

### 1. Notification permission prompt is launched automatically on every cold start while permission is absent
In `MainActivity.onCreate`, Android 13+ checks `POST_NOTIFICATIONS` and immediately launches the runtime permission request whenever it is not granted. There is no app-level rationale, feature-context gate, or persisted "asked" state in this activity. This couples the permission prompt to startup rather than to the user's first use of alliance announcements or screen-capture notification features.

**Impact:** poor permission UX and repeated prompt attempts after denial (subject to Android's own runtime-permission suppression rules). Users can be asked before understanding why notifications are useful.

**Recommendation:** request permission contextually after an explanatory screen/action, record the request state where appropriate, and provide a settings route when denied. Keep notification functionality optional.

### 2. Token synchronization is not gated by notification permission
`MainActivity.onResume` calls `FcmPushManager.syncToken(this)` regardless of the result of the notification permission check. This can leave a valid push registration on the server while Android suppresses notification display because the user denied permission.

**Impact:** unnecessary push fan-out and stale expectations about delivery; not evidence of private message disclosure, since the push payload is separately designed without message content.

**Recommendation:** make permission state explicit in token-registration policy, or document why token registration while denied is intentionally retained (for example, to avoid losing the token when permission is later enabled). Reconcile on permission changes.

### 3. Positive controls verified in the Coach migration path
- Profile IDs are validated against a bounded identifier pattern before legacy file access.
- Existing current-profile JSON takes precedence over legacy stores.
- Unexpected current/legacy preference types abort migration rather than silently defaulting.
- Legacy inventory values reject negatives, fractions, non-finite floats, and floats at/above the precision boundary.
- The migration checkpoint is committed before the migration is considered complete; source stores are retained for retry/recovery.
- Coach UI state is keyed by profile ID; the load effect resets the loaded state and preserves cancellation semantics.
- OCR-derived resource observations are merged through `mergeProgressionStocks`; the screen comment and merge call make explicit that empty/uncertain observations must not erase confirmed quantities.

No new data-loss or cross-profile defect was demonstrated in the inspected progression lifecycle.

## Changes
Audit report only. No application source, SQL, Supabase production data, or configuration changed.

## Validation status
Source inspection only. No tests, lint, Gradle build, APK compilation, or GitHub Actions were run, in accordance with the instruction to defer global validation until all audit lots are complete.
