# Groupe 4433–4452 — cartographie des écritures cloud et prérequis du fencing

## Périmètre vérifié

Audit du mécanisme de sauvegarde des profils de jeu Supabase, après les constats des groupes 4373–4432. Sources relues sur `android/rebuild-from-main` :

- `android/app/src/main/java/com/landsofjail/assistant/data/SupabaseAuthRepository.kt` — blob SHA `fc7dca218d0901b17b5aee6531496e4c6113eff2`.
- `android/app/src/main/java/com/landsofjail/assistant/data/CloudProfileAutoSyncWorker.kt` — blob SHA `15b93800b0782348a1adff68c00f48f8514a4d86`.
- `android/app/src/main/java/com/landsofjail/assistant/data/CloudProfileSyncStatusStore.kt` — blob SHA `e1dfd826113c793437c88fd742c51a721c3d99f6`.
- `android/app/src/main/java/com/landsofjail/assistant/data/CloudProfileBatchIdentity.kt` — blob SHA `015f8eb82549a0405c81ca78372370b107186733`.
- `android/app/src/main/java/com/landsofjail/assistant/data/BackupStorageCoordinator.kt` — blob SHA `0a3e899bad8bda82011f613d036edb7ca06b5889`.
- `android/app/src/main/java/com/landsofjail/assistant/ui/CloudPlayerProfileBackupCard.kt` — blob SHA `90856fefdfaecebf6f0f9fed3d3424077cf92be8`.
- Migration initiale `supabase/migrations/20261123124619_add_private_game_account_profiles.sql` — blob SHA `f8aa53c24a9f63d6fcfbc42e61648a92839fc709`.

## Cartographie des chemins observés

1. **Écriture REST centralisée** : `SupabaseAuthRepository.syncGameAccountProfile` réalise actuellement la lecture de `updated_at`, la comparaison locale, puis un POST initial ou un PATCH CAS sur `/rest/v1/game_account_profiles`. C'est le point unique d'écriture directe identifié dans le dépôt lors de cette lecture.
2. **Synchronisation automatique** : `CloudProfileAutoSyncWorker.doWork` prépare les instantanés sous `BackupStorageCoordinator.withExclusive`, puis appelle `syncGameAccountProfile` après la libération du verrou local.
3. **Sauvegarde manuelle** : `CloudPlayerProfileBackupCard` prépare également son lot sous le verrou local, puis appelle directement la même méthode `syncGameAccountProfile`. Elle maintient sa propre boucle de synchronisation et son propre état d'interface.
4. **Lecture / restauration de profils cloud** : `fetchGameAccountProfiles` lit les lignes REST. Les callbacks de restauration des profils manquants ou d'un profil sélectionné appliquent les données localement ; ils ne constituent pas une voie d'écriture de profil cloud dans le code examiné.
5. **Restauration ZIP locale** : `LandsOfJailApp` remplace des données locales via le coordinateur. Le verrou protège les écritures locales concurrentes, mais il n'annule pas un instantané cloud déjà sorti du verrou et en cours de transfert.

## Conclusion technique

Le fencing doit couvrir plus que la fonction d'envoi : une restauration ZIP locale doit obtenir un nouvel epoch serveur avant que l'application puisse considérer la nouvelle génération locale comme synchronisable. Le Worker et la sauvegarde manuelle doivent capturer et transmettre le même jeton d'epoch. Le serveur doit vérifier atomiquement, dans une transaction qui verrouille la ligne du profil, le jeton d'epoch et la révision attendue avant de modifier `state`.

La migration devra également supprimer la possibilité de contourner le RPC par POST/PATCH REST direct pour les rôles clients. Les droits de lecture nécessaires à `fetchGameAccountProfiles` peuvent être conservés. Les permissions SQL devront être vérifiées explicitement, avec contrôle de `auth.uid()`, `search_path` fixe pour toute fonction `SECURITY DEFINER`, et tests d'accès croisé entre utilisateurs.

### Séquence de réalisation recommandée

- Introduire `restore_epoch` non décroissant et les fonctions transactionnelles de préparation de restauration et d'écriture conditionnelle.
- Vérifier le cas de première création (absence de ligne), la concurrence sur cette création et le verrouillage de ligne.
- Convertir `syncGameAccountProfile` en appel RPC et faire transporter l'epoch par le Worker **et** le chemin manuel.
- Faire obtenir un nouvel epoch à chaque restauration ZIP locale avant de valider la génération restaurée pour la synchronisation.
- Révoquer les écritures REST directes aux rôles clients seulement après conversion de tous les appelants.
- Ajouter des tests SQL de concurrence/permissions et des tests Android couvrant les deux appelants, les reprises et les restaurations.

## Décision pour ce groupe

Aucun changement partiel de schéma ou de client n'a été publié. Ajouter uniquement la colonne, ou seulement un contrôle côté Android, laisserait une fenêtre de concurrence ou un chemin de contournement. L'implémentation complète exige une migration coordonnée avec les deux appelants et le parcours de restauration ; elle est conservée comme chantier du groupe suivant plutôt que de présenter un fencing incomplet comme une protection effective.

Aucune migration n'a été exécutée sur le projet Supabase réel. Aucune donnée cloud n'a été modifiée. Aucun test, lint, build, compilation, APK ou workflow Actions n'a été lancé, conformément à la consigne de différer la campagne globale jusqu'à la fin des chantiers.

## Référence

- Branche : `android/rebuild-from-main`
- Groupe : `4433–4452`
- Résultat : audit des chemins d'écriture terminé ; implémentation atomique reportée, sans patch incomplet.
