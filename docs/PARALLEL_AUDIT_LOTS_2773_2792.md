# Groupe 2773–2792 — isolation des clés de file de captures par profil

Branche : android/rebuild-from-main

## Correction

- Validation de profileId avant lecture et écriture de la file.
- Format admis : 8 à 80 caractères parmi A-Z, a-z, 0-9, _ et -, cohérent avec le registre d'ownership.
- Refus du préfixe réservé corrupt_backup_. Sans cette règle, une file pourrait recevoir une clé queue_corrupt_backup_…, alors que les parcours de nettoyage/export la classent parmi les métadonnées de quarantaine et l'ignorent comme file active.
- En cas d'identifiant invalide, lecture vide et écriture refusée avant toute mutation des préférences. Une file préexistante reste intacte.

## Tests ajoutés

- Identifiants vides, trop courts et préfixe réservé rejetés.
- Identifiants stables ordinaires acceptés.
- Vérification qu'aucune clé ambiguë n'est créée et qu'une file préexistante n'est pas écrasée.

Tests écrits mais non exécutés. Aucun build, compilation, lint, workflow GitHub Actions ou APK lancé. Aucun fichier de capture, profil, compte, session ou donnée Supabase modifié. main inchangée.

## Fichiers modifiés

- android/app/src/main/java/com/landsofjail/assistant/ui/LandsOfJailApp.kt
- android/app/src/test/java/com/landsofjail/assistant/ui/CaptureAnalysisQueueStoreTest.kt
- docs/CLOUD_BACKUP_AUDIT.md
