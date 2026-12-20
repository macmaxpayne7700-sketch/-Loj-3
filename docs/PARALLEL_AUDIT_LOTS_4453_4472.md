# Groupe 4453–4472 — audit transactionnel avant migration de fencing

## Sources relues

Branche `android/rebuild-from-main` :

- `android/app/src/main/java/com/landsofjail/assistant/data/SupabaseAuthRepository.kt` — blob SHA `fc7dca218d0901b17b5aee6531496e4c6113eff2`.
- `android/app/src/main/java/com/landsofjail/assistant/data/CloudProfileAutoSyncWorker.kt` — blob SHA `15b93800b0782348a1adff68c00f48f8514a4d86`.
- `android/app/src/main/java/com/landsofjail/assistant/data/CloudProfileSyncStatusStore.kt` — blob SHA `e1dfd826113c793437c88fd742c51a721c3d99f6`.
- `android/app/src/main/java/com/landsofjail/assistant/ui/CloudPlayerProfileBackupCard.kt` — blob SHA `90856fefdfaecebf6f0f9fed3d3424077cf92be8`.
- `android/app/src/main/java/com/landsofjail/assistant/ui/LandsOfJailApp.kt` — blob SHA `70d84af328c6ed193c5e3188b9e524d6bd58de78`.

## Flux et points de passage confirmés

### 1. Synchronisation automatique

Le Worker construit une liste d'instantanés sous `BackupStorageCoordinator.withExclusive`, libère ensuite le verrou, puis appelle `syncGameAccountProfile` profil par profil. Il lit la dernière révision locale acquittée dans `CloudProfileSyncStatusStore`, marque le profil SYNCING et stocke la nouvelle révision après le succès.

Point important : l'instantané est immuable après sa sortie du verrou local. Le mécanisme de génération local ne peut donc pas empêcher à lui seul un envoi déjà commencé après une restauration.

### 2. Sauvegarde manuelle

La carte manuelle passe elle aussi par `syncGameAccountProfile`. La centralisation de l'envoi est favorable : le remplacement par RPC pourra se faire dans le dépôt, mais le jeton d'epoch devra être capturé au même moment que l'instantané et transmis depuis ce chemin également. Une conversion du Worker seul laisserait une voie non protégée.

### 3. Restauration d'un profil cloud individuel

Le flux `restoreCloudPlayerProfile` prend le verrou de stockage, invalide les autosaves en attente, vérifie le compte propriétaire et écrit les données restaurées localement. Il actualise ensuite l'état Compose. Il faut réserver un nouvel epoch serveur avant que cette restauration locale puisse être considérée comme prête à resynchroniser.

### 4. Récupération groupée des profils cloud manquants

`restoreMissingCloudProfiles` fait de même sous le verrou exclusif : invalidation des autosaves, contrôle de session, planification, attribution de propriété, puis commit atomique SharedPreferences des profils et progressions. Cette voie ajoute des profils sans remplacer les profils locaux existants. Elle doit néanmoins être incluse dans l'invalidation de fencing, car elle modifie la génération locale et peut être suivie d'une synchronisation.

### 5. Restauration ZIP locale

`reloadProfilesAfterBackupRestore` recharge la liste de profils, l'identité active, la progression et les données de l'archive après l'import. Le flux d'import utilise le verrou local et invalide les autosaves en attente, mais aucune preuve de fencing cloud n'est actuellement associée à la nouvelle génération restaurée. L'epoch doit être acquis dans le parcours d'import, avant la finalisation qui rend les nouveaux profils synchronisables.

## Invariants requis pour l'implémentation

1. **Un seul ordre serveur par profil** : les opérations de préparation de restauration et d'écriture doivent verrouiller la même clé `(user_id, profile_id)` dans une transaction PostgreSQL.
2. **Jeton capturé avec les données** : un snapshot doit transporter l'epoch lu sous la même section critique que les données du profil. Le Worker ne doit pas relire un epoch plus récent après avoir construit un ancien snapshot.
3. **Comparaison atomique** : l'RPC d'upload doit comparer l'epoch reçu et la dernière révision distante attendue, puis effectuer l'UPDATE dans la même transaction.
4. **Première création concurrente** : l'absence de ligne doit être sérialisée par création de la ligne/contrainte unique, puis verrouillage ; deux premiers uploads ne doivent jamais s'écraser.
5. **Toutes les voies couvertes** : Worker, sauvegarde manuelle, restauration individuelle, restauration groupée et import ZIP.
6. **Aucun contournement REST** : après conversion des appelants, les rôles clients ne doivent plus pouvoir POST/PATCH directement la table. La lecture RLS peut rester autorisée.
7. **Restauration hors ligne** : si l'epoch ne peut pas être réservé, l'application peut conserver la restauration locale si le parcours le permet, mais doit conserver un état explicite « non synchronisable / fencing à réconcilier » et ne jamais envoyer un ancien snapshot en prétendant être protégé.
8. **Changement de compte** : toutes les RPC doivent vérifier `auth.uid()` et l'identité de session doit être revalidée après l'opération.

## Risques à ne pas masquer

- Réserver un epoch puis échouer avant la fin de la restauration est sûr contre les anciens Workers (ils deviennent obsolètes), mais exige une reprise propre.
- Si l'application est hors ligne pendant l'import ZIP, elle ne peut pas prétendre avoir obtenu un nouveau jeton serveur. La restauration locale et sa synchronisation doivent donc être dissociées.
- Les appareils avec une révision locale historique mais sans epoch devront passer par une réconciliation explicite ; ne pas adopter silencieusement l'epoch courant puis écraser l'état distant.
- Révoquer les écritures REST avant d'avoir converti les deux appelants provoquerait une panne de sauvegarde. Révoquer après conversion mais sans test des permissions serait également insuffisant.

## Décision

Aucun changement SQL ou Kotlin partiel n'a été publié dans ce groupe. Le dépôt ne contient pas encore le mécanisme de fencing et les parcours de restauration multiplient les points d'entrée ; une migration isolée ou un jeton lu après snapshot donnerait une fausse garantie de concurrence.

Le prochain changement doit être livré comme une tranche cohérente : migration avec RPC de réservation et d'upload, transport du jeton dans le modèle de snapshot et le statut, conversion des deux appelants, intégration des restaurations, puis révocation REST. Si cette tranche ne peut pas être couverte complètement par les tests écrits, garder les écritures directes en place et documenter explicitement l'état transitoire au lieu de déclarer la protection active.

Aucune migration n'a été exécutée sur le projet Supabase réel. Aucune donnée cloud n'a été modifiée. Aucun test, lint, build, compilation, APK ou workflow Actions n'a été lancé.
