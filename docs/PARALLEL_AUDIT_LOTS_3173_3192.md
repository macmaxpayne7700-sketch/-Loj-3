# Groupe 3173–3192 — validation stricte des champs texte de l'outbox cloud

Date : 16/12/2026  
Branche : `android/rebuild-from-main`  
Registre maître : [Issue #5](https://github.com/macmaxpayne7700-sketch/-Loj-3/issues/5)

## Défaut constaté

La lecture des snapshots persistés valide déjà les nombres avec une méthode stricte. Les trois champs textuels de l'enveloppe — `profileId`, `accountId` et `payloadJson` — doivent respecter le même contrat de type JSON : une chaîne réelle, et non une valeur d'un autre type qui pourrait être convertie.

## Correction

- Ajout de `JSONObject.getExactString(name)`.
- Vérification explicite que la valeur lue est une instance de `String`.
- Utilisation de cette méthode pour `profileId`, `accountId` et `payloadJson`.
- Les enveloppes mal formées sont rejetées par le chemin de lecture existant ; elles ne sont pas supprimées, ce qui conserve les éléments utiles au diagnostic.
- Aucun changement au format des snapshots valides ni à la logique d'accusé de réception.

## Test ajouté — non exécuté

`CloudProfilePendingSnapshotStoreTest.nonStringEnvelopeIdentityAndPayloadFieldsAreRejectedAndPreserved` vérifie les valeurs numériques, tableaux, objets et booléens dans les trois champs concernés. Chaque enveloppe invalide doit être refusée et son fichier conservé.

## Fichiers modifiés

- `android/app/src/main/java/com/landsofjail/assistant/data/CloudProfilePendingSnapshotStore.kt`
- `android/app/src/test/java/com/landsofjail/assistant/data/CloudProfilePendingSnapshotStoreTest.kt`
- `docs/CLOUD_BACKUP_AUDIT.md`

## Commits

- Code : `9c5dad356c487b4e9cd189f8510e3a17100b35d4`
- Test : `9dc83fbd7b95abc143fb520c27cb45bdbac61b4a`
- Audit : `e1e587e9e38c3457fd67849ca41687d43ce2500d`

## Limites et protection des données

Tests écrits mais non exécutés. Aucun test, compilation, lint, build, workflow GitHub Actions ou APK lancé. Aucun profil, archive, capture, compte, session, jeton ou contenu Supabase modifié ou supprimé. Aucun appel réseau, aucune migration et aucun changement de schéma/politique Supabase. `main` et les branches historiques restent intactes.
