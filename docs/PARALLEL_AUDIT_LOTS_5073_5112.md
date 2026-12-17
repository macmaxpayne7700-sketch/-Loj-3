# Lots 5073–5112 — révisions cloud lors de la restauration inter-appareils

Date : 2026-12-17  
Branche : `android/rebuild-from-main`

## Défaut confirmé

Le mécanisme de synchronisation compare chaque écriture à la dernière révision distante acquittée sur cet appareil (`CloudProfileSyncStatusStore.Status.remoteRevision`). C'est une protection essentielle contre l'écrasement d'une modification faite depuis un autre appareil.

Les deux parcours de restauration cloud rétablissaient les données du profil et son propriétaire, mais ne rétablissaient pas cette révision :

- restauration individuelle : la ligne cloud fournit `updated_at`, mais le callback transmettait uniquement le profil, le propriétaire et la progression Coach ;
- restauration groupée : `planCloudProfileRestore` validait les lignes cloud mais ne conservait pas leur `updated_at` dans le plan appliqué.

Après restauration, une modification locale suivie d'une synchronisation partait donc avec `expectedRemoteUpdatedAt = null`. Comme le profil existait déjà dans le cloud, le dépôt refusait correctement l'écriture comme conflit. Cela empêchait aussi bien l'écrasement dangereux que la reprise normale de la synchronisation.

## Correctif appliqué

1. **Restauration individuelle**
   - Le callback transmet désormais le `updated_at` exact de la ligne cloud.
   - La restauration refuse une révision absente ou hors limite.
   - Après le commit local réussi, le statut du profil est marqué `SYNCED` avec cette révision distante.
   - Si la sauvegarde du statut échoue, l'interface avertit l'utilisateur : la synchronisation reste bloquée par sécurité.

2. **Restauration groupée**
   - Le plan ignore maintenant les lignes qui ne possèdent pas de révision distante valide.
   - Après le commit local atomique, chaque profil ajouté reçoit son propre statut `SYNCED` avec le `updated_at` de sa ligne source.
   - L'enregistrement de chaque révision est tenté indépendamment, même si une autre échoue.
   - L'interface signale si une ou plusieurs révisions n'ont pas pu être enregistrées.

3. **Régression**
   - Tests source-wiring pour vérifier que la restauration individuelle enregistre la révision après le commit local.
   - Tests source-wiring pour vérifier que la restauration groupée rattache la révision à chaque profil ajouté.
   - Test du plan de restauration : une ligne sans révision exploitable est rejetée.

## Garanties et limites

- La révision enregistrée est celle du snapshot effectivement téléchargé. Si le cloud change entre la lecture et la restauration locale, cette révision devient obsolète et la prochaine écriture sera refusée par le contrôle CAS. C'est le comportement sûr.
- Les statuts sont dans un fichier SharedPreferences distinct du registre des profils : le profil restauré est commité d'abord, puis sa révision. Si le second commit échoue, le message avertit et le contrôle de synchronisation reste conservateur (révision absente ou ancienne, donc conflit plutôt qu'écrasement).
- Ce correctif ne résout pas la course plus large du snapshot ancien envoyé après une restauration ZIP. Le fencing côté Supabase, documenté dans les groupes 4373–4492, reste nécessaire.
- L'outbox durable `CloudProfilePendingSnapshotStore` ne remplace pas le fencing serveur et n'a pas été intégrée comme chemin d'envoi dans ce groupe.

## Fichiers modifiés

- `android/app/src/main/java/com/landsofjail/assistant/ui/LandsOfJailApp.kt`
- `android/app/src/main/java/com/landsofjail/assistant/ui/CloudPlayerProfileBackupCard.kt`
- `android/app/src/main/java/com/landsofjail/assistant/data/CloudGameAccountProfilePayload.kt`
- `android/app/src/test/java/com/landsofjail/assistant/ui/CloudProfileRestoreCompatibilityTest.kt`
- `android/app/src/test/java/com/landsofjail/assistant/data/CloudGameAccountProfileRestorePlanTest.kt`

## Commits

- `3a2b972aaddd535b574571a7b38ec8c4d04d0637` — import du registre de statut de synchronisation.
- `4b0796675b582189056e5aa66bcff57b6f6760c2` — enregistrement de la révision après restauration individuelle et groupée.
- `f984bed988015eb0cd0ed26b09d2a0631d6f247f` — transmission de la révision par le composant de restauration individuelle.
- `3ce017188e97ea213c85759a120b4a7232481fa7` — validation des révisions dans le plan de restauration.
- `dc893253e94a9ed565fe913ee0a135e1b508c540` — tests de restauration individuelle et groupée.
- `5b630d2d98f74f49aa53216a88d5d0bc634433c2` — test de rejet d'une révision absente.
- `e3a92c5f8e5011b66b69e0d9e3b4f1bc0f1cff7e` — tentative indépendante d'enregistrement de chaque révision en restauration groupée.

## Vérifications différées

Les fichiers modifiés ont été relus via GitHub et les ajouts attendus sont présents. Aucun test n'a été exécuté, aucun lint, aucune compilation, aucun build, aucun APK ni workflow Actions, conformément à la consigne d'attendre la fin de tous les groupes. Aucune migration SQL, modification RLS ou donnée Supabase de production n'a été touchée.
