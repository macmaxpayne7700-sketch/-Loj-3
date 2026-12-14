# Lots 365 à 369 — revue OCR des robots et conservation des incertitudes

Branche : `android/rebuild-from-main`

Périmètre : audit du passage entre la boîte de revue des captures et la fusion dans le profil joueur.

## Lot 365 — anomalie de confirmation

- La confirmation de revue recalculait le drapeau global `RobotRecord.incertain` uniquement à partir du niveau et des niveaux de compétences manquants.
- Une incertitude déjà présente sur la rareté, la puissance ou un autre champ pouvait donc disparaître.
- Les drapeaux `RobotSkill.incertain` et leurs motifs n'étaient pas explicitement préservés par cette étape.

## Lot 366 — règle de sécurité

- Valider la boîte de revue signifie accepter l'analyse dans le profil, pas confirmer automatiquement chaque champ OCR.
- L'incertitude du robot et celle de chaque compétence doivent survivre tant qu'une confirmation manuelle explicite n'a pas été réalisée.
- Les champs manquants restent signalés ; aucune valeur n'est inventée.

## Lot 367 — fonction de normalisation ajoutée

- Ajout de `preserveRobotReviewUncertainty` dans `GameModels.kt`.
- La fonction conserve l'incertitude globale et celle des compétences, les motifs disponibles, et signale les niveaux/compétences manquants.
- La confirmation manuelle dédiée `applyManualRobotEdit(... confirmAllData = true)` reste le parcours explicite pour lever les incertitudes.
- Commit : `37ae03e16845a373ce6f15dc376e6ef621d3b156`.

## Lot 368 — raccordement à la revue

- `LandsOfJailApp.kt` utilise désormais la fonction commune lors de la confirmation de la capture.
- Les robots continuent à passer par la fusion centrale et la sauvegarde du profil ; aucune écriture directe du résultat OCR non revu n'est ajoutée.
- Commit : `9a2299106b86969d63c7d11bde3685f7b42173d9`.

## Lot 369 — tests de régression

- Tests ajoutés : conservation des incertitudes globales et par compétence ; signalement du niveau/compétence manquants ; robot complet et confirmé qui reste non incertain.
- Commit : `6a41f467d8f7b2fad7dcc86999e07f213e0aba81`.
- Tests écrits mais non exécutés.

## État de validation

- Audit statique : effectué.
- Correction de code et tests : commits ci-dessus.
- Tests, lint, build et APK : non exécutés.
- Actions GitHub : non lancées.
- Supabase, profils sauvegardés et données sur les appareils : non modifiés.
- `main` : intacte.
