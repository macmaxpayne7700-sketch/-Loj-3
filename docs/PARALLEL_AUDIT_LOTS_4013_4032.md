# Audit parallèle — lots 4013–4032

## Périmètre
Audit du cycle de synchronisation cloud : outbox locale, générations, accusés de réception, politique de retry, session Supabase et protection contre les conflits inter-appareils.

## Fichiers examinés
- `CloudProfilePendingSnapshotStore.kt`
- `CloudProfileAutoSyncWorker.kt`
- `CloudProfileSyncStatusStore.kt`
- `CloudProfilePayloadValidator.kt`
- `CloudProfilePendingSnapshotStoreTest.kt`
- `CloudProfileAutoSyncWorkerPolicyTest.kt`

## Vérifications
- Les snapshots sont isolés par identifiant de compte et de profil.
- Les générations et accusés de réception sont persistés séparément et lus avec une limite stricte de taille.
- Les générations ne peuvent pas être réutilisées après accusé de réception; le dépassement de Long.MAX_VALUE échoue sans retour à zéro.
- Un artefact corrompu ou surdimensionné n'est pas silencieusement écrasé ni supprimé.
- Les accès concurrents sont sérialisés par verrou JVM et verrou de fichier inter-processus; les appels imbriqués réutilisent le verrou externe.
- L'accusé de réception distant est persisté avant suppression du snapshot; la lecture termine le nettoyage après interruption.
- Le worker épingle le compte attendu, vérifie la session avant chaque envoi, ignore les profils invités/non revendiqués et valide les payloads avant écriture.
- Les conflits de révision et de compte sont terminaux; seules les erreurs réseau transitoires identifiées sont relançables. Une IOException locale générique ne déclenche pas de retry.
- Après une écriture distante réussie, un échec de persistance du statut local ne provoque pas de rejeu aveugle du payload.

## Résultat et décision
Aucun défaut nouveau suffisamment démontré dans le périmètre examiné. Aucun changement de code ni test redondant ajouté. Les risques résiduels d'intégration entre le flux de sauvegarde au premier plan et l'outbox restent à suivre dans un audit de câblage dédié; ce groupe ne prétend pas que l'outbox est utilisée par tous les chemins de sauvegarde.

## Préservation et tests
Aucune donnée utilisateur ni configuration Supabase modifiée. Aucun test, lint, compilation, build APK ou workflow Actions lancé. La campagne complète reste différée jusqu'à la fin des audits.
