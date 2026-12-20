# Lot 388 — Verrouillage des restaurations concurrentes

Date : 14 décembre 2026  
Branche : `android/rebuild-from-main`

## Défaut reproduit par lecture du flux UI

La restauration ZIP dans `restoreCloudArchive` marque immédiatement `isBackupImporting = true`, puis réalise l'import dans une coroutine. Le composant Compose peut remettre son indicateur local `busy` à false dès que le callback a accepté le lancement, avant que l'import asynchrone soit terminé.

En parallèle, `restoreCloudPlayerProfile` construisait auparavant `nextProfiles` depuis l'état UI courant, puis attendait `BackupStorageCoordinator.withExclusive` pour enregistrer cette liste. Si une restauration ZIP détenait le verrou en premier, une restauration de profil cloud démarrée dans l'intervalle pouvait ensuite écrire son ancien instantané et annuler une partie de la restauration complète.

## Correction appliquée

Dans `LandsOfJailApp.kt`, `restoreCloudPlayerProfile` refuse désormais de commencer lorsqu'une sauvegarde/export, un import, une pause des autosaves, un export verrouillé ou une adoption de profil est en cours. Le refus intervient avant la construction de `nextProfiles` et avant la coroutine d'écriture.

Le contrôle s'ajoute aux gardes déjà présentes pour la file de captures, l'analyse et la revue OCR. Aucun contenu local ou distant n'est effacé par ce refus.

## Validation

- Modification du code : effectuée.
- Relecture du bloc modifié : effectuée ; le refus retourne avant de construire l'instantané.
- Tests unitaires/instrumentés : non exécutés.
- Build, lint, GitHub Actions et APK : non lancés.
- Supabase : non modifié.

## Test à ajouter/valider dans le lot K

1. Démarrer une restauration ZIP et maintenir l'import en cours.
2. Tenter de restaurer un profil cloud depuis l'interface.
3. Vérifier le refus explicite et l'absence de commit de profil cloud.
4. Vérifier qu'après fin de l'import, une restauration de profil cloud autorisée fonctionne et ne supprime pas les autres profils.

Commit correctif : `a7107918454e8c6ad162cd4d4b87010cfe9f7d71`.
