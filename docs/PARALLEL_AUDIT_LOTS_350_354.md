# Lots 350 à 354 — OCR robots et sûreté du rapprochement visuel

Branche : `android/rebuild-from-main`

Périmètre : audit statique du parseur OCR, du modèle robot, de l'écran Robots et du comparateur de portraits. Aucun build, test, lint, workflow GitHub Actions ou déploiement Supabase n'a été lancé.

## Lot 350 — état réel de l'OCR robot

- `ScreenRecognitionEngine` classe bien les captures contenant des indices de robot dans la catégorie `robots`.
- `LandsOfJailOcrParser.parseLocalOcrText` produit actuellement puissance générale, ressources et héros, mais aucun `RobotRecord`.
- Les données nom/niveau/puissance/rareté/compétences ne sont donc pas extraites automatiquement par ce parseur. La saisie manuelle de `RobotsScreen` reste disponible.
- Conclusion : reconnaissance de catégorie ≠ lecture des statistiques du robot. La restauration du parseur robot reste ouverte.

## Lot 351 — protection des identités de portraits

- Les modèles de portrait sont limités aux dimensions exactes du catalogue local fourni.
- Les variantes d'un même `robotId` sont regroupées avant le calcul de la marge.
- Un identifiant de catalogue associé à plusieurs noms est rejeté.
- Une similarité trop faible ou trop proche d'un autre robot ne renvoie aucune identité confirmée.
- Un portrait ne renseigne jamais niveau, rareté, modules ou compétences.

## Lot 352 — correction de débordement des dimensions

- Défaut corrigé : les comparaisons `width * height` en `Int` pouvaient déborder et donner une égalité erronée avec une taille de tableau.
- Ajout de `hasExactRobotPortraitPixelCount`, qui vérifie dimensions positives, calcul en `Long`, borne `Int.MAX_VALUE` et égalité exacte avec le nombre de pixels.
- La validation est appliquée à la construction des modèles de catalogue et à l'entrée de `RobotPortraitMatcher.match`.
- Commit : `5d8a60153348ff21635133961cd3aeab71911c9c`.

## Lot 353 — tests de régression ajoutés

- Cas de débordement `65_536 × 65_536`.
- Cas de dépassement `Int.MAX_VALUE × 2`.
- Dimensions nulles/négatives.
- Correspondance exacte et refus d'une taille de tableau incorrecte.
- Commit : `363ca124fa772d2dab135a22cea3a98ec735097c`.
- Tests écrits mais non exécutés.

## Lot 354 — intégration encore nécessaire

À traiter avant de déclarer l'OCR robot terminé :

1. définir les zones et libellés de l'écran robot à partir de captures de référence réelles ;
2. extraire séparément nom, niveau, puissance, rareté et chaque compétence ;
3. associer les champs à leur niveau de confiance et conserver les valeurs déjà confirmées ;
4. n'utiliser le portrait que comme indice d'identité, jamais comme source de statistiques ;
5. empêcher le mélange de plusieurs robots d'une même capture et afficher les champs ambigus à confirmer ;
6. ajouter des tests de parsing multilingue et de captures partielles.

## État de validation

- Audit de code : effectué sur les fichiers cités.
- Modifications : deux commits sur la branche de travail.
- Tests : non exécutés.
- Build/APK : non lancés.
- `main` : non modifiée.
- Supabase : non modifié.
