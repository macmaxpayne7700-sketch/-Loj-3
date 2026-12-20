# Groupe 4153–4172 — audit OCR, extraction numérique et géométrie des crops

## Périmètre

- `LandsOfJailOcrParser.kt` : extraction des ressources, héros, robots, puissance et nombres localisés.
- `OcrImagePreprocessor.kt` : crop du badge de puissance, prétraitement et remappage des coordonnées.
- `RobotPortraitMatcher.kt` : validation du catalogue, comparaison et seuils d'identification.
- `ScreenRecognitionEngine.kt` : classification textuelle multi-écrans.
- Tests numériques, multilingues, robots et prétraitement.

## Défaut confirmé et corrigé

### Géométrie VIP invalide pouvant faire échouer le crop OCR

`createHomePowerBadgeCrop` utilisait les coordonnées OCR de la boîte VIP sans valider le rectangle complet. Une boîte avec `vip.left` au-delà de la largeur de l'image pouvait produire une borne minimale supérieure à la borne maximale dans `coerceIn`, déclenchant une `IllegalArgumentException`. Des coordonnées extrêmes pouvaient aussi faire déborder les opérations de soustraction avant le calcul des limites.

Le crop est une passe OCR facultative : une géométrie invalide doit être ignorée, pas faire échouer l'analyse de la capture.

Correctif dans `OcrImagePreprocessor.kt` :
- refus des bitmaps de dimensions inférieures ou égales à 1;
- validation préalable de la boîte VIP entière : gauche, haut, droite, bas, ordre et limites de l'image;
- retour `null` avant tout calcul géométrique si la boîte est invalide;
- les coordonnées validées garantissent que les soustractions et extensions verticales restent dans les bornes du bitmap.

Test ajouté dans `OcrImagePreprocessorRegressionTest.kt` :
`powerBadgeCropRejectsMalformedOrOutOfBoundsVipGeometry`

Il couvre une boîte entièrement à droite, des coordonnées négatives, un haut/bas hors image, un rectangle inversé et des valeurs Int extrêmes. Le test vérifie que le crop facultatif retourne `null` au lieu de lever une exception.

## Autres contrôles réalisés

### Extraction numérique et ressources

- Les séparateurs de milliers, espaces fines, décimales localisées et suffixes K/M/B sont analysés sans convertir les nombres mal formés.
- Les valeurs non finies après multiplication sont rejetées.
- Les ressources multilingues sont extraites indépendamment de la puissance explicite.
- Aucun changement supplémentaire n'a été justifié par les cas inspectés.

### Robots et portraits

- Les identités robot sont reconnues par noms connus et alias canoniques; les lignes contenant plusieurs robots ne partagent pas leurs statistiques.
- Les statistiques non explicitement libellées ou les compétences non visibles ne sont pas inventées.
- Les portraits ne sont comparés qu'à des templates locaux vérifiés; les variantes d'un même robot sont regroupées par identifiant.
- Les noms contradictoires pour un identifiant, les similarités faibles et les candidats trop proches sont refusés.

### Classification des écrans

- Les libellés sont normalisés sans accents et comparés comme expressions/mots entiers, avec prise en charge des caractères CJK.
- Les mots génériques exigent du contexte; les égalités entre catégories ne sont pas tranchées par l'ordre du dictionnaire.
- Le score est explicitement heuristique et nécessite une confirmation visuelle.

## Commits

- Correctif OCR : `c1184cc2c75bca98a6635382d777564359b3253f`
- Test de régression : `89a7948fcdfb19b0a739bab22b9ca4575f6cc183`

## Vérifications différées

Les fichiers modifiés ont été relus après publication. Le test est écrit mais non exécuté. Aucun test, lint, compilation, build, APK ou workflow GitHub Actions n'a été lancé; la campagne complète reste différée jusqu'à la fin des audits.
