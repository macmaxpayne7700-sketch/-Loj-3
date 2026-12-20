# Audit parallèle — lots 4033–4052

## Périmètre
Raccordement entre l'autosauvegarde du profil actif, le statut local Cloud et le worker WorkManager persistant.

## Fichiers examinés
- `android/app/src/main/java/com/landsofjail/assistant/ui/LandsOfJailApp.kt`
- `android/app/src/main/java/com/landsofjail/assistant/data/CloudProfileAutoSyncWorker.kt`
- `android/app/src/main/java/com/landsofjail/assistant/data/CloudProfileSyncStatusStore.kt`
- `android/app/src/main/java/com/landsofjail/assistant/data/BackupStorageCoordinator.kt`
- `android/app/src/test/java/com/landsofjail/assistant/data/CloudProfileAutoSyncWorkerWiringTest.kt`

## Défaut confirmé
Le flux du profil actif :
1. commit le snapshot local;
2. écrit le statut Cloud `QUEUED`;
3. attend 900 ms dans l'effet Compose;
4. exécute directement `syncGameAccountProfile`.

Le worker WorkManager filtre explicitement le profil actif avec `profiles.filterNot { it.id == activeProfileId }`. Il ne peut donc pas reprendre le statut `QUEUED` du profil actif après arrêt du processus, annulation de l'effet ou interruption avant l'envoi réseau.

Le test de câblage existant `activeProfileRemainsSingleWriterUntilDurableOutboxHandoffIsImplemented` confirme actuellement cette séparation et affirme que le worker n'utilise pas l'outbox.

## Risque
Un état local déjà durable peut rester en attente sans travail persistant associé. Le statut UI peut indiquer QUEUED, mais aucun travail WorkManager ne garantit la reprise du profil actif. Le flux secondaire n'est pas concerné de la même façon.

## Décision
Défaut enregistré comme chantier de correction prioritaire. Pas de modification partielle du worker dans ce groupe : inclure simplement le profil actif sans modifier son producteur risquerait de créer deux auteurs concurrents (envoi direct Compose et worker) et des doubles écritures CAS. Le correctif doit transférer proprement la responsabilité au worker persistant, avec une seule voie d'envoi et un test de reprise après interruption.

## Préservation et tests
Aucune donnée utilisateur ni configuration Supabase modifiée. Aucun test, lint, compilation, build APK ou workflow Actions lancé. Le correctif et sa validation sont reportés au groupe suivant pour éviter un raccordement incomplet.
