# Lots 5313–5352 — audit de l'acquittement local après CAS cloud

## Périmètre inspecté

- `android/app/src/main/java/com/landsofjail/assistant/data/CloudProfileAutoSyncWorker.kt`
- `android/app/src/main/java/com/landsofjail/assistant/data/CloudProfileSyncStatusStore.kt`
- `android/app/src/main/java/com/landsofjail/assistant/data/SupabaseAuthRepository.kt`
- `android/app/src/test/java/com/landsofjail/assistant/data/CloudProfileAutoSyncWorkerWiringTest.kt`
- `android/app/src/test/java/com/landsofjail/assistant/data/CloudProfileSyncStatusStoreTest.kt`

## Fenêtre de défaillance confirmée

Le worker effectue un CAS cloud puis persiste localement l'état `SYNCED` et la révision exacte retournée par le serveur (`remoteRevision`). Si le CAS distant réussit mais que `statusStore.write(... SYNCED, remoteRevision = committedRevision)` renvoie `false`, le worker retourne immédiatement `Result.success()`.

Le choix est volontairement documenté par le test `successfulRemoteCasIsNotBlindlyRetriedWhenLocalSyncedStatusCommitFails` : il évite de rejouer aveuglément une écriture dont le serveur a déjà confirmé le succès. C'est une protection raisonnable contre un second envoi avec une révision obsolète.

Cependant, le client se retrouve alors dans une situation ambiguë :
- le cloud détient la nouvelle version et sa révision ;
- le statut local reste généralement `SYNCING` avec l'ancienne `remoteRevision` (ou le statut antérieur si l'écriture SYNCING n'a pas persisté) ;
- le worker ne demande pas de retry ;
- la récupération du marqueur `SYNCING` après 15 minutes peut ré-enqueue le même profil, mais repart toujours de l'ancienne révision acquittée ;
- le CAS suivant peut donc devenir un conflit, alors que le changement précédent venait de cet appareil.

## Ce qui est déjà protégé

- Le worker vérifie que l'écriture locale du statut `SYNCING` réussit avant d'envoyer au serveur.
- Les révisions cloud sont conservées lors des transitions non réussies.
- Les tests vérifient le stockage/rechargement de la révision et explicitement l'absence de retry aveugle après succès distant + échec du commit local.
- Les tests actuels ne simulent pas la panne de persistance après CAS réussi, ni une réconciliation du résultat distant.

## Conclusion et piste de conception

Ce n'est pas un défaut à corriger en relançant simplement le worker : ce serait dangereux. Il manque un protocole de réconciliation pour la fenêtre « serveur validé / client n'a pas pu enregistrer l'ACK ».

Pistes à spécifier avant patch :
1. conserver un identifiant d'opération idempotent ou un hash/empreinte du snapshot envoyé ;
2. exposer une lecture serveur authentifiée permettant de vérifier si le cloud contient exactement cette opération/snapshot ;
3. si la preuve concorde, enregistrer la révision distante observée et passer `SYNCED` sans renvoyer le payload ;
4. si la preuve ne concorde pas, garder l'état ambigu et demander une résolution sûre, sans adopter une révision distante inconnue ;
5. tester crash/échec de SharedPreferences immédiatement après CAS, redémarrage, reprise, et changement de compte.

Aucun patch n'est appliqué dans ce lot : la réconciliation doit être conçue avec le contrat serveur et ne peut pas être simulée côté client.

## Validation

- Rapport d'audit uniquement ; aucun code applicatif modifié.
- Aucun test, lint, compilation, build, APK ou workflow GitHub Actions exécuté.
- Aucun changement Supabase, SQL, RLS ou production.
- Branche examinée : `android/rebuild-from-main`.
- `main` doit rester inchangée.
