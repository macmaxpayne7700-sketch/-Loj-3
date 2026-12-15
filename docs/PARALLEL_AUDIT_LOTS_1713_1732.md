# Audit parallèle — lots 1713–1732

Date : 15 décembre 2026  
Branche : `android/rebuild-from-main`

## Résultat

Le texte du compteur des images importées en attente est désormais produit par une fonction dédiée, avec une formulation singulier/pluriel selon la quantité et une traduction explicite dans les sept langues : français, anglais, allemand, turc, russe, chinois et italien.

La fonction normalise les valeurs négatives à zéro par sécurité. Le tableau de bord utilise cette fonction à la place du texte inline précédent. Le bouton d'analyse des images en attente et son callback restent inchangés.

## Fichiers modifiés

- `android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt`
- `android/app/src/main/java/com/landsofjail/assistant/ui/DashboardPendingImportsLabel.kt` (nouveau)
- `android/app/src/test/java/com/landsofjail/assistant/ui/DashboardPendingImportsLabelTest.kt` (nouveau)

## Contrôles effectués

1. Vérification du HEAD de la branche avant intervention.
2. Lecture du compteur d'images importées en attente.
3. Vérification du rendu du libellé lorsque le compteur vaut 1.
4. Vérification du rendu lorsque plusieurs images sont en attente.
5. Extraction du texte dans une fonction dédiée.
6. Ajout du singulier français.
7. Ajout du pluriel français.
8. Ajout du singulier anglais.
9. Ajout du pluriel anglais.
10. Ajout du singulier allemand.
11. Ajout du pluriel allemand.
12. Ajout du texte turc.
13. Ajout du singulier russe.
14. Ajout du pluriel russe.
15. Ajout du texte chinois.
16. Ajout du singulier italien.
17. Ajout du pluriel italien.
18. Normalisation des compteurs négatifs à zéro.
19. Ajout de tests couvrant les sept langues et les deux formes.
20. Vérification que le bouton et son callback ne changent pas.

## État des validations

- Tests unitaires : ajoutés, non exécutés conformément à la consigne de différer les validations globales.
- Build, Lint, tests globaux et APK : non lancés.
- Actions GitHub : non déclenchées volontairement.
- Profils, captures, sauvegardes et Supabase : aucune donnée modifiée.
- Branche `main` : inchangée (`592b02bbe25cf575beaa6bb1983b6cbb95f3465a`).
- HEAD de la branche de travail après ce groupe : `06e139798f6da1bce7406a3259029608a15a6ab6`.

## Suite

Groupe suivant : lots 1733–1752. Les validations globales et la génération APK restent différées jusqu'à la fin des chantiers.