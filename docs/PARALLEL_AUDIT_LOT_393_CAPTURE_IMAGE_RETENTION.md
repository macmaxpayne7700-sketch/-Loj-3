# Lot 393 — conservation des images et nettoyage des captures

Date : 2026-12-14  
Branche : `android/rebuild-from-main`  
Base : `81c27c9becfb213cd2e47bb9c279759fd7666118`

## Périmètre

- `OrphanedAnalysisCaptureCleanup.kt`
- `OrphanedCaptureSourceCleanup.kt`
- `CaptureTempFileCleanup.kt`
- `PlayerProfileBackupArchive.kt`
- `LandsOfJailApp.kt` : persistance de la file, confirmation et action « Fermer la file ».

## Résultats

1. **Images d’analyses protégées par les profils.** Le nettoyeur d’images de staging lit toutes les analyses de tous les profils persistés et protège les fichiers locaux existants situés directement dans `analysis-captures`. Une analyse conservée dans un profil reste donc protégée même si son élément de file est ensuite effacé.
2. **Files en attente protégées.** Le nettoyeur ajoute aux références les fichiers de chaque file persistée. Si une entrée de file est mal formée, si son type de préférence est inattendu, si le JSON est invalide ou si un fichier référencé est absent/hors répertoire, le passage de nettoyage s’arrête sans supprimer de fichier.
3. **Quarantaine respectée.** La présence d’une clé `queue_corrupt_backup_*` suspend le nettoyage des images de staging.
4. **Nettoyage strictement limité.** Seuls les noms UUID et extensions autorisés, dans le répertoire canonique privé, non référencés et âgés de plus de 24 heures sont supprimés. Les fichiers récents, arbitraires et les chemins externes sont préservés.
5. **Sources MediaProjection séparées.** Les JPEG finalisés du répertoire `captures` sont protégés par les URI de toutes les inbox de profils. Les inbox corrompues suspendent le nettoyage. Seuls les fichiers au nom `capture_<timestamp>_<nonce>.jpg` non référencés et anciens sont candidats.
6. **Écritures temporaires séparées.** Le nettoyeur des fichiers `.tmp` ne touche pas aux JPEG finaux. Il se limite aux fichiers `capture_*.tmp` anciens et situés directement dans le répertoire canonique.
7. **Images restaurées par ZIP.** Le nettoyage de `PlayerProfileBackupArchive` est sérialisé par `BackupStorageCoordinator.withExclusive`. Il conserve les images SHA-256 encore référencées dans les profils et abandonne le nettoyage si le snapshot des profils ne peut pas être décodé.
8. **Effacement de file sans effacement d’historique.** Le bouton « Fermer la file » vide uniquement la file persistée. Les analyses et leurs références d’image restent dans le profil ; les fichiers correspondants restent donc protégés.

## Conclusion

Aucun défaut certain de suppression prématurée d’une image référencée n’a été établi dans le parcours inspecté. Aucun changement Kotlin n’est justifié par cet audit.

Les scénarios de concurrence extrême entre confirmation, nettoyage et effacement de file, ainsi que les tests d’intégration de restauration, restent à valider dans le groupe K. Les tests existants de nettoyeurs ont été lus mais non exécutés.

## Impact

- Aucun code applicatif modifié.
- Aucun test, lint, build Gradle, workflow Actions ou APK lancé.
- Aucune donnée utilisateur modifiée.
- Aucune intervention Supabase.
- Branche `main` non touchée.
