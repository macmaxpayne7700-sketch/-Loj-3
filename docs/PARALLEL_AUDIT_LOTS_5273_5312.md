# Lots 5273–5312 — audit de la progression des synchronisations cloud par compte

## Périmètre inspecté

- `android/app/src/main/java/com/landsofjail/assistant/data/CloudProfileAutoSyncWorker.kt`
- `android/app/src/main/java/com/landsofjail/assistant/data/CloudProfileSyncStatusStore.kt`
- `android/app/src/main/java/com/landsofjail/assistant/ui/CloudPlayerProfileBackupCard.kt`
- `android/app/src/main/java/com/landsofjail/assistant/MainActivity.kt`
- `android/app/src/main/java/com/landsofjail/assistant/data/SupabaseAuthRepository.kt`
- `android/app/src/test/java/com/landsofjail/assistant/data/CloudProfileAutoSyncWorkerPolicyTest.kt`
- `android/app/src/test/java/com/landsofjail/assistant/data/CloudProfileAutoSyncWorkerWiringTest.kt`

## Défaut confirmé — un profil en conflit ou en erreur peut bloquer tous les profils suivants

Le worker construit son instantané en parcourant les profils locaux et en ne filtrant que par propriété du compte (`ownership.canSync(profile.id, expectedUserId)`). Il ne filtre pas les profils selon leur état de synchronisation : `QUEUED`, `SYNCING`, `SYNCED`, `CONFLICT` ou `ERROR`.

Ensuite, il traite la liste dans l'ordre. À la première erreur d'envoi :
- le profil courant reçoit un état `CONFLICT`, `QUEUED` (si erreur réseau temporaire) ou `ERROR` ;
- l'erreur est relancée et la boucle s'arrête ;
- les profils suivants de l'instantané ne sont pas traités.

Conséquence importante : si le premier profil appartenant au compte est en conflit CAS ou en erreur permanente, chaque exécution ultérieure reconstruit encore la liste complète et retente ce même profil en premier. Le worker peut donc échouer à nouveau au même endroit et empêcher indéfiniment la synchronisation automatique des profils suivants. Le statut `CONFLICT` est terminal dans la politique de retry, mais n'est pas exclu du prochain instantané.

## Reprise actuellement disponible et limite

L'écran de sauvegarde récupère les marqueurs `SYNCING` ou `QUEUED` âgés de plus de 15 minutes et ré-enqueue le worker. `MainActivity.onResume()` et l'authentification réussie ré-enqueue également le travail du compte.

Ces mécanismes relancent toutefois le même traitement complet ; ils ne contournent pas un profil bloquant en état `CONFLICT` ou `ERROR`. Le polling de l'écran n'est pas un mécanisme autonome hors écran : il s'exécute seulement tant que la carte est composée.

## Tests présents et lacune

Les tests actuels couvrent la classification des erreurs fatales, réseau et conflit, le fencing par révision distante, l'enqueue après authentification et la récupération des statuts périmés. Ils ne couvrent pas un lot multi-profils où le premier profil est en conflit/erreur et où les suivants doivent malgré tout progresser.

## Décision

Audit seulement, aucun correctif de comportement appliqué dans ce lot. Exclure silencieusement les profils `CONFLICT` ou `ERROR` pourrait masquer une erreur ou empêcher une reprise attendue. Il faut définir une politique explicite :
1. isoler les erreurs par profil et poursuivre les profils indépendants ;
2. préserver le statut individuel et la révision acquittée de chaque profil ;
3. réserver les retries WorkManager aux erreurs temporaires ;
4. prévoir une action explicite de résolution/reprise pour les états `CONFLICT` et `ERROR` ;
5. ajouter des tests d'intégration multi-profils : conflit en première position, erreur permanente, panne réseau temporaire, changement de compte et nouvelle tentative après résolution.

## Validation

- Rapport d'audit uniquement ; aucun code applicatif modifié.
- Aucun test, lint, compilation, build, APK ou workflow GitHub Actions exécuté, conformément à la consigne d'attendre la fin de tous les lots.
- Aucun changement Supabase, SQL, RLS ou production.
- Branche examinée : `android/rebuild-from-main`.
- `main` doit rester inchangée.
