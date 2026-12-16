# Audit parallèle — groupe 3233–3252

Date : 16/12/2026  
Branche : android/rebuild-from-main

## Objectif
Renforcer la protection des archives cloud locales pendant le nettoyage des fichiers abandonnés.

## Défaut confirmé
cleanupAbandonedCloudBackupArchives() supprimait les archives générées dont lastModified() était antérieur au seuil de 24 heures. La valeur zéro, qui signifie que l’horodatage n’est pas disponible ou exploitable, satisfaisait cette comparaison et pouvait être traitée comme une date très ancienne.

## Correction
- Lire l’horodatage une seule fois.
- Préserver systématiquement les fichiers dont lastModified() est inférieur ou égal à zéro.
- Continuer à ne supprimer que les ZIP du répertoire privé, correspondant au préfixe/suffixe attendus et dont l’âge est connu et supérieur à 24 heures.

## Test ajouté
- PlayerProfileBackupArchiveTest.cleanupPreservesCloudArchiveWhenModificationTimeIsUnknown() : impose un horodatage nul et vérifie que l’archive reste présente et que le nettoyage ne la compte pas comme supprimée.

Le test est ajouté mais **non exécuté**, conformément à la consigne de différer la validation globale.

## Fichiers modifiés
- android/app/src/main/java/com/landsofjail/assistant/data/PlayerProfileBackupArchive.kt
- android/app/src/test/java/com/landsofjail/assistant/data/PlayerProfileBackupArchiveTest.kt
- docs/CLOUD_BACKUP_AUDIT.md

## Validation différée
Aucun test, compilation, lint, build, workflow GitHub Actions ou APK n’a été lancé. Le comportement sur appareil et le nettoyage après arrêt forcé restent à valider lors de la phase de tests finale.

## Protection des données
Aucune archive réelle, sauvegarde utilisateur, capture, donnée de profil, compte, session, jeton ou donnée Supabase modifiée ou supprimée. La branche main n’a pas été modifiée.
