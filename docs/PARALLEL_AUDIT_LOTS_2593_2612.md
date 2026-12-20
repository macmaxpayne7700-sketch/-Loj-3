# Groupe 2593–2612 — intégrité des empreintes de restauration ZIP

Date : 16/12/2026  
Branche : `android/rebuild-from-main`

## Correctif

- Ajout de `validateBackupChecksumValues()` dans `PlayerProfileBackupArchive.kt`.
- Chaque valeur de `checksums_sha256` doit être une chaîne de exactement 64 caractères hexadécimaux. Les lettres hexadécimales majuscules et minuscules restent acceptées, comme dans la comparaison SHA-256 existante.
- Le contrôle est effectué dès la lecture du manifeste, avant la comparaison des fichiers, le décodage du contenu des profils et toute écriture de données restaurées.
- Les valeurs JSON numériques, booléennes, nulles, les chaînes de longueur incorrecte et les caractères non hexadécimaux sont rejetés explicitement.
- Les vérifications existantes de présence et de correspondance des entrées du ZIP sont conservées.

## Tests

- Ajout de `backupChecksumManifestRequires64CharacterHexStrings()`.
- Cas valides : empreintes de 64 caractères hexadécimaux, y compris majuscules.
- Cas invalides : longueur 63, caractère non hexadécimal, nombre, null et booléen.
- Tests ajoutés mais **non exécutés**, selon la règle de différer la validation globale.

## Périmètre

- Aucun profil existant, fichier de capture, compte, session ou contenu Supabase modifié.
- Aucun changement au mécanisme de synchronisation automatique.
- Aucun test, compilation, build, lint, GitHub Actions ou APK lancé.
- `main` reste inchangée.

## À valider plus tard

La phase finale devra exécuter les tests complets et vérifier sur appareil une restauration réussie ainsi que les scénarios d'échec/retour arrière.
