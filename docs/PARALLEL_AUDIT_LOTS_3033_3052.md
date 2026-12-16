# Groupe de lots 3033–3052 — cohérence du statut des conflits cloud

## Périmètre

Suivi de la classification des échecs du Worker de synchronisation automatique des profils secondaires. Les lots sont un groupe de suivi ; ils ne représentent pas 20 fonctionnalités indépendantes.

## Défaut constaté

La fonction `isRetryableCloudSyncFailure` parcourait déjà les causes imbriquées et refusait de réessayer les conflits de révision et changements de compte. En revanche, la branche qui persistait le statut `CONFLICT` examinait uniquement le message de l'exception externe. Lorsqu'un client/repository enveloppait le conflit métier dans une `IOException`, le Worker pouvait persister `ERROR` au lieu de `CONFLICT`.

## Correction réalisée

Fichier : `android/app/src/main/java/com/landsofjail/assistant/data/CloudProfileAutoSyncWorker.kt`

- Ajout de `isCloudSyncConflict(Throwable)`.
- Parcours borné aux huit premières causes, comme la politique de reprise.
- Détection commune des messages de conflit en français/anglais et des changements de compte.
- Réutilisation du résolveur pour décider du statut durable après un échec distant.
- La politique de reprise utilise le même résolveur : un conflit encapsulé reste non réessayable.

## Régression ajoutée

Fichier : `android/app/src/test/java/com/landsofjail/assistant/data/CloudProfileAutoSyncWorkerWiringTest.kt`

Test : `wrappedCloudConflictsKeepTheConflictStatusClassification()`

Couvre :
- conflit de révision encapsulé dans une `IOException` ;
- changement de compte encapsulé ;
- vérification que ces cas ne sont pas réessayables ;
- erreur locale ordinaire non classée comme conflit.

**Test écrit, non exécuté.**

## Contrôles de sécurité et de périmètre

- Aucun changement au protocole réseau, au compare-and-swap Supabase ou aux données distantes.
- Aucun profil, capture, compte, session, sauvegarde ou secret modifié/supprimé.
- Aucun changement à `main) ni aux branches historiques.
- Aucun build, compilation, lint, test global, workflow GitHub Actions ou APK lancé.
- Validation finale et exécution des tests restent différées jusqu'à la clôture des groupes, selon la consigne.

## Fichiers modifiés

- `android/app/src/main/java/com/landsofjail/assistant/data/CloudProfileAutoSyncWorker.kt`
- `android/app/src/test/java/com/landsofjail/assistant/data/CloudProfileAutoSyncWorkerWiringTest.kt`
- `docs/CLOUD_BACKUP_AUDIT.md`
- `docs/PARALLEL_AUDIT_LOTS_3033_3052.md`
