# Audit parallèle — groupe 3213–3232

Date : 16/12/2026
Branche : android/rebuild-from-main

## Objectif
Vérifier et verrouiller le comportement des parseurs JSON locaux face aux propriétés dupliquées dans les enveloppes cloud persistées.

## Résultat de la revue
Les deux magasins s'appuient sur org.json.JSONObject. Son parseur refuse les noms de propriétés dupliqués. Aucun défaut de production nécessitant une modification du code n'a été confirmé. Le risque est désormais couvert explicitement par des tests de non-régression.

## Tests ajoutés
- CloudProfileSyncStatusStoreTest.duplicateStatusJsonPropertiesAreRejectedAndPreserved : injecte deux valeurs contradictoires pour state. La lecture doit retourner null et la valeur brute doit rester dans SharedPreferences.
- CloudProfilePendingSnapshotStoreTest.duplicateSnapshotEnvelopePropertiesAreRejectedAndPreserved : injecte deux valeurs contradictoires pour profileId. La lecture doit retourner null et le fichier brut doit rester intact.

## Fichiers modifiés
- android/app/src/test/java/com/landsofjail/assistant/data/CloudProfileSyncStatusStoreTest.kt
- android/app/src/test/java/com/landsofjail/assistant/data/CloudProfilePendingSnapshotStoreTest.kt
- docs/CLOUD_BACKUP_AUDIT.md

## Validation différée
Les tests ont été ajoutés mais ne sont pas exécutés. Aucun test, compilation, lint, build, workflow GitHub Actions ou APK n'a été lancé.

## Protection des données
Uniquement des valeurs synthétiques dans les tests. Aucune sauvegarde réelle, capture, donnée de profil, compte, session, jeton ou donnée Supabase modifiée ou supprimée. La branche main n'a pas été modifiée.
