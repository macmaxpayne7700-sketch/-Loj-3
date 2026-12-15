# Audit parallèle — lots 1733–1752

Date : 15 décembre 2026  
Branche : `android/rebuild-from-main`

## Résultat

Amélioration responsive de la ligne « images importées en attente » du panneau Capture du tableau de bord.

- Sur les largeurs de contenu inférieures à 420 dp, le libellé et le bouton d'analyse sont empilés verticalement ; le bouton prend toute la largeur disponible. Cela évite que les traductions longues se retrouvent comprimées à côté du bouton sur les petits téléphones.
- À partir de 420 dp, la présentation reste horizontale.
- Le texte continue d'utiliser `dashboardPendingImportsLabel`, donc les sept langues, dont l'italien, restent prises en charge.
- Le callback `onAnalyzeImportedImages` et le traitement des captures ne changent pas.

## Fichiers modifiés

- `android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt`
- `android/app/src/test/java/com/landsofjail/assistant/ui/DashboardLayoutTest.kt`

## Contrôles effectués pour les 20 lots

1. Vérification du HEAD de la branche.
2. Lecture de la ligne de compteur des imports en attente.
3. Vérification du comportement horizontal existant.
4. Identification du risque de compression sur les petits écrans.
5. Ajout d'une disposition verticale sous 420 dp.
6. Bouton d'analyse étendu à la largeur disponible en mode étroit.
7. Conservation de la disposition horizontale à partir de 420 dp.
8. Extraction du seuil dans une fonction testable.
9. Vérification à 320 dp.
10. Vérification à 360 dp.
11. Vérification juste sous le seuil (419 dp).
12. Vérification au seuil (420 dp).
13. Vérification à 600 dp.
14. Vérification à 900 dp.
15. Conservation du libellé localisé centralisé.
16. Conservation des sept langues.
17. Conservation du callback d'analyse.
18. Ajout d'un test du seuil responsive.
19. Vérification statique de la présence du helper et du test dans GitHub.
20. Vérification que les changements ne touchent ni les données ni les sauvegardes.

## État des validations

- Test de seuil ajouté, non exécuté.
- Build, Lint, tests globaux et APK : non lancés.
- Actions GitHub : non déclenchées volontairement.
- Profils, captures, sauvegardes et Supabase : aucune donnée modifiée.
- Branche `main` : inchangée (`592b02bbe25cf575beaa6bb1983b6cbb95f3465a`).
- HEAD de la branche de travail après ce groupe : `8a908f39f4dc93d6afb4c9806283af818fb111dc`.

## Suite

Groupe suivant : lots 1753–1772. Les validations globales et la génération APK restent différées jusqu'à la fin des chantiers.