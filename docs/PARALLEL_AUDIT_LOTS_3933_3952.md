# Audit parallèle — lots 3933–3952

## Périmètre
Restauration des archives ZIP locales et cloud : intégrité des archives, reprise après échec d'import, cohérence des profils et progression Coach, et prévention des restaurations partielles.

## Fichiers audités
- `PlayerProfileBackupArchive.kt`
- `ProgressionProfileMigration.kt`
- `CloudGameAccountProfilePayload.kt`
- `CloudProfilePayloadValidator.kt`
- `CloudGameAccountProfileRestorePlanTest.kt`
- `PlayerProfileBackupArchiveTest.kt`
- Flux de restauration ZIP et de profils cloud dans `LandsOfJailApp.kt`.

## Vérifications
1. Le ZIP est d'abord copié dans un fichier temporaire privé avec une limite de taille. Le répertoire central est vérifié avant lecture des entrées locales.
2. Les noms d'entrées centrales et locales doivent correspondre exactement. Les doublons, chemins absolus, séparateurs Windows, traversées de répertoires, entrées inattendues et tailles excessives sont refusés.
3. Les SHA-256 du manifeste sont strictement validés et comparés au contenu réel avant restauration.
4. Les images sont écrites dans des fichiers temporaires, puis vérifiées avant d'être publiées. Une capture référencée absente ou une URI externe dans l'archive fait échouer l'import.
5. Le snapshot complet des préférences antérieures est capturé avant remplacement. En cas d'échec du commit, les profils, profil actif, journaux, préférences Coach/SvS et marqueurs concernés sont restaurés avec leurs types d'origine. Si le rollback échoue, les images sont conservées pour récupération.
6. Le nettoyage après interruption est prudent : si les profils locaux sont illisibles ou qu'une URI d'image ne peut pas être canonisée, les images potentiellement référencées sont conservées.
7. La restauration cloud individuelle vérifie le propriétaire sous verrou de session, associe la progression Coach au même identifiant de profil et enregistre profil, progression et propriété dans un même commit.
8. La restauration cloud groupée est additive : elle refuse les doublons d'identifiant cloud, les profils déjà présents, les propriétaires étrangers, les incohérences d'identité/nom et les payloads invalides. Elle conserve le profil actif local.
9. Les anciens enregistrements cloud sans enveloppe Coach restent compatibles. L'absence de progression dans un ancien format n'est pas interprétée comme une instruction de supprimer des données locales.

## Renforcement réalisé
Ajout du test `skipsCloudRowWhenCoachProgressionContainsInvalidTimestamp` dans `CloudGameAccountProfileRestorePlanTest.kt`. Il vérifie qu'une ligne cloud contenant une progression Coach avec un horodatage négatif est rejetée intégralement, sans ajouter le profil partiellement.

## Conclusion
Aucun défaut de production démontré dans le périmètre audité ne justifie une modification du mécanisme de restauration. Les contrôles existants couvrent les frontières ZIP, l'intégrité, le rollback et l'association de la progression Coach. Le test ajouté verrouille le rejet d'une progression invalide au moment de préparer une restauration groupée.

## Validation différée
Test ajouté mais non exécuté. Aucun test, lint, build, APK ou workflow GitHub Actions n'a été lancé. Conformément à la consigne, la campagne complète de tests sera lancée seulement après la fin et la vérification de tous les chantiers.
