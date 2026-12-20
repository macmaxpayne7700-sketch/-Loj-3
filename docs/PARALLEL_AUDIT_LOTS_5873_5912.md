# Groupe 5873–5912 — audit du calculateur de progression

## Périmètre
Audit ciblé de `src/components/UpgradeCalculatorView.tsx`, en particulier la lecture des stocks OCR/manuels utilisés par le comparateur de ressources du calculateur de bâtiments.

## Défaut confirmé
La fonction `findScannedResourceAmount` acceptait une valeur numérique dès lors qu'elle n'était pas NaN. Des valeurs `Infinity`, `-Infinity` ou négatives pouvaient donc être présentées comme un stock disponible et fausser le diagnostic « stock suffisant / manque ». Le chemin de conversion texte pouvait également produire un nombre non fini ou hors de la plage entière sûre de JavaScript après multiplication.

## Correctif appliqué
Commit code : `bde9647b102fa013b2bec53db5f3d5a926ec4cef`.

- Les valeurs numériques sont maintenant acceptées uniquement si elles sont finies, non négatives et dans la plage sûre de JavaScript.
- Une valeur numérique invalide ne bloque pas la recherche : la fonction poursuit avec le texte disponible ou la ressource suivante.
- Le parsing des suffixes k/m/b vérifie désormais le résultat arrondi avec `Number.isSafeInteger` et rejette les valeurs négatives/non sûres.
- Aucun coût, catalogue de jeu ou stock persistant n'a été modifié.

## Vérifications et limites
- Le bloc source modifié a été relu avant écriture et remplacé de manière ciblée.
- Les tests globaux, tests unitaires, lint, compilation, build APK et GitHub Actions n'ont pas été lancés, conformément à la consigne de différer la campagne de tests jusqu'à la fin des lots.
- Aucun changement Supabase ou production.
- Cet audit ne valide pas l'exactitude des montants du catalogue de coûts du jeu ; il sécurise uniquement l'interprétation des quantités de ressources.

## État du chantier
Dépôt de travail : `macmaxpayne7700-sketch/-Loj-3`, branche `android/rebuild-from-main`. Le dépôt GitHub 1 n'a pas été utilisé.
