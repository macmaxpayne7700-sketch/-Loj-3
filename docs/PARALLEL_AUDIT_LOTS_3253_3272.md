# Audit parallèle — groupe 3253–3272

Date : 16/12/2026
Branche : android/rebuild-from-main

## Défaut confirmé
CloudProfileSyncStatusStore utilisait SharedPreferences.getString() sans protection. Si la clé contenait une valeur d’un autre type (par exemple entier ou booléen), Android pouvait lever ClassCastException pendant read() ou requeueStaleSyncing(), interrompant le flux appelant.

## Correction
- Détecter la présence de la clé avant lecture.
- Intercepter ClassCastException et retourner un résultat fermé (null/false).
- Ne pas migrer une valeur legacy de type incorrect.
- Si une clé scoped existe mais est invalide, ne pas contourner le problème en retombant sur une ancienne valeur legacy.
- Ne supprimer, écraser ou réparer automatiquement aucune valeur corrompue : elle reste disponible pour diagnostic.

## Test ajouté
CloudProfileSyncStatusStoreTest.wrongSharedPreferenceTypesFailClosedWithoutCrashingOrOverwriting() couvre une valeur entière pour le statut par compte, la tentative de reprise stale, puis une valeur booléenne dans la clé legacy. Le test vérifie l’absence de crash et la conservation des valeurs exactes. Test ajouté mais **non exécuté**.

## Fichiers modifiés
- android/app/src/main/java/com/landsofjail/assistant/data/CloudProfileSyncStatusStore.kt
- android/app/src/test/java/com/landsofjail/assistant/data/CloudProfileSyncStatusStoreTest.kt
- docs/CLOUD_BACKUP_AUDIT.md

## Validation différée
Aucun test, compilation, lint, build, workflow GitHub Actions ou APK n’a été lancé. Validation globale et appareil réservés à la fin des chantiers.

## Protection des données
Aucune donnée réelle, archive, capture, compte, session, jeton ou donnée Supabase modifiée ou supprimée. La branche main reste intacte.
