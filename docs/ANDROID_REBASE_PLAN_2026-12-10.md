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


## Implementation update — 2026-12-10

### Offline backup and restore

- Added `PlayerProfileBackupArchive.kt` for the current `loj_assistant` / `player_profiles_v1` model.
- Added Android SAF actions in the app bar menu: **Exporter mes profils** and **Importer une sauvegarde**.
- The archive contains all saved profiles, the active profile ID, Gorilla damage history, and image bytes referenced by profile analyses.
- Images are stored once per SHA-256 digest and restored into app-private storage; analysis URIs are rewritten to the destination device's local file URI.
- Validation checks the archive format/version, exact entry set, checksums, image names/digests, profile IDs, active profile, ZIP paths, duplicate entries, entry counts, and size limits (32 MiB/image, 1,000 images, 160 MiB total).
- Import validates the complete archive and writes restored image files before committing the profile keys and optional legacy metadata snapshots in one SharedPreferences file. Authentication and unrelated local preferences are not replaced.
- Newly selected screenshots are copied into app-private storage after selection so later backups do not depend on temporary picker/share URI grants. The picker now uses OpenMultipleDocuments and attempts to retain read permission.

### Legacy source-phone compatibility

- Confirmed the previous app stored flat data in `lands_of_jail_account_v1`, including `analyses`, `pending_background_analyses`, `heroes`, `resources`, `current_power`, and older progression/alliance fields.
- Added `LegacyProfileMigration.kt`: when the current multi-profile data is empty, it migrates compatible legacy analyses (including pending analyses), heroes, resources, power, robots found in analyses, and Gorilla history into a current `SavedPlayerProfile`. It does not delete or modify the old preferences.
- Legacy preferences with no current-model equivalent, including alliance workspace/progression metadata and `offline_routine` values, are serialized into `legacy_account_preferences_v1` and `legacy_routine_preferences_v1` inside the current preferences during export. Sensitive keys containing token/password/secret/session/auth are excluded.
- These legacy extras are preserved for a later UI migration; they are not yet displayed or used by the current routine/alliance screens.

### Tests and current limits

- Added Robolectric/JUnit coverage for multi-profile ZIP round-trip, image restoration, preservation of local auth data, legacy metadata preservation, invalid ZIP rejection without profile replacement, and export refusal when a referenced image is inaccessible.
- Tests have been written but **not executed**. No Gradle build, APK compilation, or GitHub Actions workflow has been launched.
- Cloud synchronization is not yet ported. Routine data is preserved as legacy metadata but current routine persistence/UI integration remains a separate task.
- Before any phone/tablet migration, finish static review and tests, then use one manual Release build only. Keep the old phone untouched until its export and the tablet's restored data have both been verified.


### Parallel audits — cloud and routines

- Current `main` Android data package contains only `GeminiAssistantRepository.kt`; it has no `SupabaseAuthRepository`, no `game_account_profiles` client, and no direct Supabase sync implementation. The older branch's Supabase repository therefore cannot be copied as-is. Cloud sync remains blocked pending review of the current backend contract, authentication/session handling, database schema and RLS.
- The current routine screen holds `routineItems` and custom minute values in Compose `remember` state only. There is no current `offline_routine` persistence path on `main`.
- Legacy `offline_routine` preference values are preserved inside the backup metadata snapshot, but are not yet mapped into the current routine UI. The next routine task is to add durable current-model storage and a safe importer for the legacy timer fields, preserving absolute end times and paused remaining durations.


### Release signing and upgrade version

- The `main` workflow was debug-only, so it could not safely provide the signed update APK required for the existing installation.
- Restored the stable keystore-based Release signing configuration in `android/app/build.gradle.kts`, using only the existing GitHub secrets and environment variables.
- Reworked the manual-only workflow to validate the keystore and alias, run `testReleaseUnitTest`, build `assembleRelease`, verify the APK signature with `apksigner`, and publish only the signed Release artifact. If signing secrets are missing or invalid, the workflow stops instead of publishing a debug APK as an update.
- Default local version is now `versionCode 2 / versionName 1.2.0`; the manual release workflow uses its run number as versionCode so each produced update is newer than the previous one.
- This workflow has not been launched.


- To reduce the near-full Actions storage quota, the release workflow no longer creates a Gradle cache. Before tests/build it removes older Android APK artifacts and `android-gradle-` caches while retaining the two latest successful APK runs; after upload it retains the three latest successful APK artifacts. The workflow remains manual-only and branch-restricted.


### Current routine persistence and phone-to-tablet transfer

- Added durable routine state in `loj_assistant/routine_items_v1`: six routine timers, enabled/paused status, absolute end timestamp, paused remaining milliseconds, custom duration and displayed duration input.
- The current routine screen loads this state and saves every user change. Countdown display remains a UI-only one-second refresh; it does not rewrite preferences every second.
- On first launch, it imports the former `offline_routine` keys (`minutes_*`, `duration_*`, `enabled_*`, `end_*`, `paused_*`) without deleting the original preference file. If the source data came through a ZIP backup, it reads the typed legacy preference snapshot preserved in `legacy_routine_preferences_v1`.
- Current routine state is now included in the ZIP archive, validated, restored with the profile data, and included in rollback if the preference commit fails.
- If an older archive has only legacy routine values, import clears the tablet's current routine-state key so the next screen load migrates the source phone's timers rather than retaining stale tablet timers.
- Added an archive round-trip test asserting that custom duration and absolute timer end time survive export/import.
- Routine persistence and migration are implemented but tests remain unexecuted pending the single planned verification run.


### Audit complémentaire — cloud, intégrité ZIP et livraison (10/12/2026)

#### Cloud existant : contrat confirmé, mais non porté sur Android

- Le dépôt web utilise Supabase Auth email/mot de passe et stocke la session dans le navigateur. Android ne possède toujours aucun client Auth/Supabase ni écran de connexion cloud.
- La table `public.game_account_profiles` utilise la clé primaire `(user_id, profile_id)`, référence `auth.users(id)`, et RLS est activée.
- Les quatre politiques SELECT/INSERT/UPDATE/DELETE sont limitées à `auth.uid() = user_id`; la politique UPDATE contient bien `USING` et `WITH CHECK`. Le SQL de migration ne montre donc pas de fuite inter-comptes dans ce périmètre.
- Le client web effectue un upsert `resolution=merge-duplicates` avec `updated_at` fourni par le client. Il compare d'abord les horodatages local/cloud au chargement, mais ne fait pas de contrôle atomique de version au moment de l'écriture. Deux appareils peuvent donc encore se remplacer mutuellement en cas de modifications concurrentes.
- Le futur client Android ne doit pas recopier ce comportement tel quel : prévoir une version/ETag ou un contrôle conditionnel côté serveur, une stratégie de conflit explicite et des suppressions représentées sans réapparition automatique des profils.
- Les images miniatures sont volontairement retirées du JSON cloud web. Le transfert ZIP local reste nécessaire pour garantir les images originales.

#### Revue statique du ZIP et de la migration

- Le ZIP vérifie manifeste, liste exacte des entrées, SHA-256, chemins, doublons, limites d'archive, identifiants de profils et présence du profil actif avant remplacement des préférences.
- Les captures restaurées sont vérifiées par empreinte et les URI sont réécrites vers le stockage privé de l'appareil cible. Les fichiers créés sont supprimés si l'import échoue.
- Point à renforcer avant transfert réel : l'import utilise actuellement un commit SharedPreferences suivi d'une tentative de rollback. Le code relu ne contient pas de journal de récupération persistant malgré la formulation antérieure du plan. Ajouter un journal transactionnel récupéré au démarrage et un test de panne simulée avant de considérer le remplacement comme pleinement résilient.
- Vérifier aussi les limites de taille des champs JSON profils/manifeste et les scénarios d'échec du rollback. Aucun test n'a été exécuté à ce stade.

#### Workflow et état de validation

- Le workflow relu est limité à `workflow_dispatch` et refuse toute branche autre que `android/rebuild-from-main`.
- Il exécute `testReleaseUnitTest`, compile un Release signé et vérifie la signature avec `apksigner`; aucun workflow n'a été lancé pendant cet audit.
- Les cinq contrôles de cette série sont terminés en lecture seule. Aucun code applicatif, secret, schéma Supabase ou donnée cloud n'a été modifié.

#### Prochaine série prioritaire

1. Ajouter et tester le journal de récupération de l'import ZIP.
2. Compléter les tests de corruption, limite de taille, URI d'image et rollback.
3. Vérifier la migration legacy au démarrage et le rafraîchissement Compose après import.
4. Concevoir le protocole cloud Android avec gestion des conflits/suppressions avant d'ajouter un SDK.
5. Vérifier la suppression d'un profil dans le web pour éviter sa résurrection lors de l'hydratation cloud.
