# Audit parallèle — lots 4313–4332

## Périmètre
Synchronisation cloud du Coach et des profils, reprise des tâches WorkManager, statuts durables et fenêtres d'interruption entre l'enregistrement local et la planification cloud.

## Défaut concret identifié
L'autosauvegarde locale persistait le statut `QUEUED`, attendait le debounce, puis demandait à WorkManager de planifier l'envoi. Si le processus Android était tué après le commit du statut `QUEUED` mais avant l'appel `enqueue`, aucun worker n'était nécessairement présent pour reprendre l'envoi. La récupération existante ne traitait que les statuts `SYNCING` abandonnés. Le profil pouvait donc rester indéfiniment « en attente » sans tâche cloud planifiée.

## Correctif appliqué
- Ajout de `requeueStaleQueued(profileId, accountId, staleBeforeMs)` dans `CloudProfileSyncStatusStore`.
- La méthode ne récupère que le statut `QUEUED` ancien, correctement décodé et appartenant au compte attendu.
- La récupération actualise durablement son horodatage et son message. Ce marqueur sert de temporisation : le sondage UI toutes les deux secondes ne rajoute pas continuellement des travaux WorkManager lorsque le réseau est indisponible.
- `CloudPlayerProfileBackupCard` récupère maintenant les marqueurs `SYNCING` abandonnés et les marqueurs `QUEUED` trop anciens, puis planifie le worker seulement si la session correspond toujours au compte attendu.
- Les chemins de synchronisation restent account-pinned; aucun jeton n'est placé dans WorkManager; le worker reste l'unique émetteur réseau.

## Tests ajoutés ou renforcés
- `staleQueuedStatusIsReenqueuedOnceAndOnlyForItsAccount` : compte étranger refusé, seuil d'ancienneté respecté, statut toujours QUEUED après récupération, horodatage renouvelé et absence de répétition immédiate.
- Test de câblage UI renforcé pour vérifier que les statuts QUEUED orphelins sont aussi récupérés.
- Tests écrits, non exécutés conformément à la consigne de différer la campagne globale.

## Fichiers modifiés
- `android/app/src/main/java/com/landsofjail/assistant/data/CloudProfileSyncStatusStore.kt`
- `android/app/src/main/java/com/landsofjail/assistant/ui/CloudPlayerProfileBackupCard.kt`
- `android/app/src/test/java/com/landsofjail/assistant/data/CloudProfileSyncStatusStoreTest.kt`
- `android/app/src/test/java/com/landsofjail/assistant/data/CloudProfileAutoSyncWorkerWiringTest.kt`

## Limites restantes
Le magasin `CloudProfilePendingSnapshotStore` reste distinct et n'est pas encore le payload source du worker; celui-ci reconstruit toujours le dernier snapshot durable depuis les profils locaux. Ce raccordement architectural n'est pas modifié ici afin de ne pas introduire deux auteurs concurrents.

## Vérifications et limites
- Sources modifiées et tests relus sur `android/rebuild-from-main`.
- Aucun test, lint, compilation, build, APK ou workflow GitHub Actions exécuté.
- Aucune opération Supabase ni mutation de données cloud.
