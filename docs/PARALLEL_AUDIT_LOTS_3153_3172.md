# Groupe 3153–3172 — couverture des statuts cloud

Date : 16/12/2026  
Branche : `android/rebuild-from-main`  
Registre maître : https://github.com/macmaxpayne7700-sketch/-Loj-3/issues/5

## Travail effectué

Renforcement des tests de `CloudProfileSyncStatusStore` sans modifier le code de production.

- La limite de 240 caractères du message est maintenant testée à la frontière : 240 acceptés, 241 refusés.
- Un horodatage négatif doit être rejeté par le parseur et rester stocké pour diagnostic.
- Les identifiants de profil vides, trop courts, trop longs, contenant des espaces ou un séparateur interdit doivent être refusés avant toute écriture.
- Le test vérifie qu'aucune clé de statut n'est créée pour ces identifiants invalides.

## Fichier modifié

`android/app/src/test/java/com/landsofjail/assistant/data/CloudProfileSyncStatusStoreTest.kt`

## Commit

- Tests : `34ebea4015651ee4abf8959fa4fb94673d6f9edd`
- Audit cloud : `26fe0a1fd511aa30505bdd72665d754e15fee87c`

## Validation et limites

Tests ajoutés mais non exécutés. Aucun test, compilation, lint, build, GitHub Actions ou APK lancé. Aucun changement de code de production, de format de stockage, de statut réel ou de données Supabase. Aucun profil, compte, session, jeton ou capture modifié ou supprimé. `main` et les branches historiques restent intactes.
