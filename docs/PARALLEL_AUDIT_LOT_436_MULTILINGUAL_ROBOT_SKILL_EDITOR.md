# Lot 436 — saisie multilingue des compétences robot

Date : 2026-12-14  
Branche : `android/rebuild-from-main`

## Défaut corrigé

L'éditeur robot découpait les compétences uniquement sur le caractère deux-points ASCII `:`. Sur les claviers chinois et japonais, le deux-points pleine chasse `：` est courant ; il restait alors intégré au nom et le niveau devenait « Inconnu ».

## Correction

- Ajout de `parseRobotSkillInputLines` dans le modèle partagé.
- Acceptation de `:` et `：`.
- Conservation du comportement pour une compétence sans niveau explicite : niveau « Inconnu » localisé par l'écran.
- L'écran Robots utilise désormais le parseur partagé ; l'ancien import inutilisé a été retiré.

## Régression

`robotSkillInputAcceptsAsciiAndFullWidthColons` couvre une compétence latine, une entrée chinoise et une entrée japonaise sans niveau.

## Validation / limites

Test écrit, non exécuté. Aucun build, workflow Actions ou APK. Le lot améliore la saisie manuelle ; il ne prétend pas extraire automatiquement les compétences depuis une capture OCR.
