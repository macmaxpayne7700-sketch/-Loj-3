# Groupe 2493–2512 — garde-fous des recommandations de héros du Coach

## Objectif
Empêcher qu'une recommandation de héros retournée par le service de conseils soit présentée comme une cible personnalisée si ce héros n'appartient pas au profil actuellement sélectionné. Ne pas traiter des compétences absentes ou incertaines comme des données vérifiées.

## Modifications
- `android/app/src/main/java/com/landsofjail/assistant/model/GameModels.kt`
  - Ajout de `constrainAdviceTargetsToOwnedRoster`.
  - Normalisation Unicode des noms (accents, casse, espaces et ponctuation) avant comparaison avec le roster.
  - Retrait des noms de cibles absents du profil.
  - Marquage explicite comme incertain lorsqu'une cible possédée a des compétences absentes, incomplètes ou signalées incertaines.
  - Ajout d'un avertissement localisé dans les sept langues de l'application : français, anglais, allemand, turc, russe, chinois et italien.
  - L'incertitude d'une recommandation ne contamine pas les recommandations suivantes.
- `android/app/src/main/java/com/landsofjail/assistant/data/GeminiAssistantRepository.kt`
  - Application du garde-fou après la réponse du service distant ou le mode de secours des guides, avant de retourner le résultat au reste de l'application.
- `android/app/src/test/java/com/landsofjail/assistant/model/TacticalAdviceRosterGuardTest.kt`
  - Tests ajoutés : héros absent retiré, normalisation des accents, compétences absentes signalées, cible vérifiée conservée, roster vide et indépendance de l'incertitude entre recommandations.
- `GameModels.kt`
  - Réécriture des conseils statiques Trial Cage en sept langues pour qu'ils demandent d'abord de choisir les héros réellement possédés et leurs compétences vérifiées, sans présenter ADA ou EDWIN comme choix automatiques.

## Limites explicites
- Le garde-fou contrôle les champs structurés `herosCibles`; il ne peut pas garantir qu'un nom arbitraire cité dans un paragraphe libre du texte distant soit absent de ce texte.
- Il ne calcule pas un classement de puissance et ne prétend pas déterminer un héros optimal lorsque les données de compétences sont manquantes ou incertaines.
- Les ratios mentionnés dans le guide restent des candidats à vérifier dans les rapports du jeu, pas des ratios universels confirmés.

## Validation
- Tests unitaires ajoutés, **non exécutés** conformément à la consigne de ne pas lancer de tests/build globaux avant la fin des groupes.
- Aucun build, lint, workflow GitHub Actions ou APK lancé.
- Aucune donnée Supabase, aucun profil, aucune capture et aucune sauvegarde utilisateur modifiés.

## Suite
Poursuivre les lots 2513–2532 sur un chantier distinct, puis réserver la validation complète et la génération APK à la phase finale.
