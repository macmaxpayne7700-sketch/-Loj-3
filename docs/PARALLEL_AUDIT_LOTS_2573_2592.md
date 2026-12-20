# Groupe 2573–2592 — validation stricte du manifeste ZIP de sauvegarde

Date : 16/12/2026  
Branche : `android/rebuild-from-main`

## Correctif de production

- `PlayerProfileBackupArchive.kt` ne convertit plus les champs `version` et `image_count` du manifeste avec `JSONObject.optInt`, qui pouvait accepter des valeurs JSON de type chaîne ou tronquer des nombres décimaux.
- Le contrôle utilise désormais le parseur numérique exact déjà présent (`BigDecimal.longValueExact`) : seuls des entiers non négatifs représentables en `Long` sont acceptés.
- La version doit être exactement `1`. Le nombre d'images doit correspondre exactement au nombre d'entrées image effectivement extraites du ZIP.
- Les autres contrôles restent en place : limites physiques et décompressées, répertoire central ZIP, noms d'entrées autorisés, SHA-256, identité des profils et restauration des images avant publication des références.

## Tests ajoutés

- `zipManifestVersionAndImageCountRequireExactNonNegativeIntegers()` couvre les valeurs valides, chaînes numériques, fractions, nombres négatifs, dépassement de `Long` et discordance du nombre d'images.
- Tests ajoutés mais **non exécutés**, conformément à la consigne de différer la validation globale.

## Périmètre et limites

- Aucun profil, fichier de capture existant, compte, session ou contenu Supabase n'a été modifié.
- Aucun raccordement de synchronisation automatique n'a été changé.
- Aucun test, build, compilation, lint, workflow GitHub Actions ou APK n'a été lancé.
- Travail limité à cette branche ; `main` doit rester inchangée.

## Résultat

Correctif et test enregistrés. La validation sur appareil et la suite de tests complète restent à faire lors de la phase finale.
