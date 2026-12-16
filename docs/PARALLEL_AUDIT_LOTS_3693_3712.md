# Audit parallèle — lots 3693–3712

## Correctif : valeurs OCR numériques non finies

Fichiers :
- `LandsOfJailOcrParser.kt`
- `OcrNumericParsingTest.kt`

### Défaut confirmé
Le parseur compact convertissait la chaîne numérique en `Double`, puis appliquait le multiplicateur K/M/B. Pour une chaîne OCR extrêmement longue, `toDoubleOrNull()` peut produire une valeur infinie (ou le produit peut devenir infini). Cette valeur non finie pouvait être propagée comme quantité de ressource ; elle ne constitue pas une mesure numérique exploitable.

### Correction
- Le résultat de conversion est contrôlé après application du multiplicateur.
- Toute valeur non finie est désormais rejetée avec `null`.
- Les formats localisés et suffixes compacts existants restent traités par le même parseur.

### Non-régression
Ajout de `rejectsValuesThatOverflowToNonFiniteDouble` couvrant un nombre de 400 chiffres, avec et sans suffixe M. Test écrit mais non exécuté.

## Validation différée
Correctif et test enregistrés sur `android/rebuild-from-main`. Aucun test, compilation, lint, build, APK ou workflow Actions lancé. Aucune donnée utilisateur, capture, profil, compte ou donnée Supabase modifiée ou supprimée. `main` et les branches historiques restent intactes.
