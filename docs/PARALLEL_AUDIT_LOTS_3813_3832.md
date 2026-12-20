# Correctif — lots 3813–3832

Branche : `android/rebuild-from-main`

## Périmètre
Coach IA — résolution et export des stocks du profil joueur.

## Défauts corrigés
1. Les observations importées dont la clé contenait un nom de ressource localisé (ex. `progression:stock:Bois`) étaient ignorées lors d'une lecture par l'identifiant canonique `wood`. Le profil acceptait pourtant ces clés, ce qui créait une incohérence entre l'écriture et la lecture.
2. `calculatorResourceStocks()` relançait un filtrage complet de l'historique pour chaque ressource, ce qui faisait croître le coût avec le produit du nombre de ressources et du nombre d'observations.

## Modifications
- Canonicalisation du suffixe de ressource des observations importées avant résolution.
- Conservation de la clé canonique pour les observations déjà normalisées.
- Indexation groupée des anciennes valeurs de stock et de l'historique par ressource avant l'export.
- Résolution inchangée quant aux modes MANUAL/AUTOMATIC/MIXED, à la provenance, aux conflits et aux valeurs OCR incertaines.
- Aucune observation n'est supprimée ou écrasée.

## Tests ajoutés
- `localizedResourceSuffixInImportedObservationResolvesToCanonicalStock` : vérifie la lecture d'une observation localisée via `wood` et `Bois`.
- `calculatorStockExportIndexesLargeObservationHistoryAndKeepsCanonicalResources` : vérifie l'export de 2 000 ressources distinctes et leurs valeurs/timestamps.

Tests écrits mais non exécutés.

## Fichiers modifiés
- `android/app/src/main/java/com/landsofjail/assistant/model/ProgressionPlayerProfile.kt`
- `android/app/src/test/java/com/landsofjail/assistant/model/ProgressionPlayerProfileTest.kt`

## Validation différée et sécurité
- Aucun test, compilation, lint, build, APK ou workflow Actions lancé.
- Aucune donnée utilisateur, profil, capture, archive, compte, session, jeton ou donnée Supabase modifié ou supprimé.
- `main` et les branches historiques restent intactes.
