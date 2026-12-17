# Groupe 5353–5392 — audit du changement de session après écriture cloud

## Périmètre
Audit statique du traitement d'identité autour de `syncGameAccountProfile`, de son appel par le worker WorkManager et du parcours de sauvegarde manuelle.

Fichiers examinés :
- `android/app/src/main/java/com/landsofjail/assistant/data/SupabaseAuthRepository.kt`
- `android/app/src/main/java/com/landsofjail/assistant/data/CloudProfileAutoSyncWorker.kt`
- `android/app/src/main/java/com/landsofjail/assistant/ui/CloudPlayerProfileBackupCard.kt`
- `android/app/src/main/java/com/landsofjail/assistant/data/CloudProfileBatchIdentity.kt`
- `android/app/src/test/java/com/landsofjail/assistant/data/CloudProfileAutoSyncWorkerWiringTest.kt`

## Défaut / risque identifié

Dans `SupabaseAuthRepository.syncGameAccountProfile`, le parcours :
1. rafraîchit la session et vérifie que son utilisateur correspond à `expectedUserId` ;
2. lit la révision distante ;
3. réalise le POST/PATCH compare-and-swap ;
4. vérifie que la réponse contient exactement une ligne modifiée ;
5. extrait la nouvelle valeur `updated_at` ;
6. vérifie ensuite `currentSession()?.user_id == active.user_id`.

Le dernier contrôle intervient **après** que la requête distante a pu être validée et que la nouvelle révision a été reçue. Si l'utilisateur se déconnecte ou change de compte pendant l'appel réseau, l'écriture peut avoir été commitée côté Supabase, mais le contrôle post-écriture transforme le résultat en échec et abandonne `committedRevision`.

Conséquence possible :
- la sauvegarde du compte d'origine existe bien dans le cloud ;
- le worker reçoit une erreur contenant « compte a changé » et la classe comme conflit ;
- le statut local du compte d'origine ne reçoit pas la nouvelle révision ;
- lors d'une reconnexion ultérieure au même compte, le client peut présenter l'ancienne révision et rencontrer un conflit artificiel.

Le parcours manuel utilise la même méthode et peut subir la même perte d'acquittement. Le contrôle d'identité au début de chaque profil empêche de poursuivre le lot après changement de compte, mais ne répare pas la révision perdue du profil déjà envoyé.

## Pourquoi aucun correctif immédiat

Il ne faut ni rejouer aveuglément le payload, ni déclarer l'envoi réussi sans disposer de la révision confirmée par le serveur.

La correction doit distinguer :
- l'identité utilisée pour autoriser la requête et à laquelle appartient la ligne distante ;
- l'identité actuellement ouverte dans l'interface au retour de l'appel ;
- le résultat distant déjà confirmé, qui doit pouvoir être acquitté dans le statut local **du compte d'origine**, même si l'interface a changé de compte entre-temps.

Une évolution sûre serait de retourner un résultat de commit explicitement lié à `active.user_id` et à `committedRevision`, puis de persister cet acquittement dans le statut account-scoped correspondant. Le contrôle de session doit empêcher les opérations suivantes du lot, pas effacer rétroactivement le résultat d'une écriture déjà commitée.

Cette évolution nécessite des tests contrôlés simulant un changement de session après la réponse serveur mais avant le retour de la méthode, pour les chemins worker et manuel. Les tests existants couvrent la classification d'un changement de compte, mais pas ce point de course après commit.

## Décision du lot

- Défaut de perte d'acquittement après commit distant identifié.
- Aucun changement Kotlin effectué : la sémantique du résultat de synchronisation doit être conçue explicitement avant modification.
- Aucun changement Supabase ou production.
- Aucun test exécuté.
- Aucun lint, build, compilation, APK ou workflow Actions lancé.

## Contrôles de périmètre

Ce rapport concerne uniquement `macmaxpayne7700-sketch/-Loj-3`, branche `android/rebuild-from-main`. La branche `main` et le dépôt GitHub 1 ne sont pas modifiés.
