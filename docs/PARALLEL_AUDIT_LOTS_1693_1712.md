# Audit parallèle — lots 1693–1712

Date : 15 décembre 2026  
Branche : `android/rebuild-from-main`

## Résultat

Les deux actions principales du panneau de capture utilisent maintenant des fonctions de libellés dédiées :
- `dashboardAnalyzeScreenLabel(language)` pour lancer l'analyse de l'écran ;
- `dashboardImportImageLabel(language)` pour importer une image depuis l'appareil.

Les libellés existants sont conservés dans les sept langues, dont l'italien. Les callbacks des boutons et leur comportement n'ont pas été modifiés.

Fichiers :
- `android/app/src/main/java/com/landsofjail/assistant/ui/DashboardCaptureActionLabels.kt` (nouveau)
- `android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt` (utilise les deux fonctions)
- `android/app/src/test/java/com/landsofjail/assistant/ui/DashboardCaptureActionLabelTest.kt` (nouveau)

## Contrôles effectués pour les 20 lots

1. Vérification du HEAD de la branche.
2. Inspection du bouton d'analyse immédiate.
3. Inspection du bouton d'import d'image.
4. Identification des textes actuellement affichés.
5. Extraction du libellé d'analyse d'écran.
6. Extraction du libellé d'import d'image.
7. Conservation du texte français d'analyse.
8. Conservation du texte anglais d'analyse.
9. Conservation du texte allemand d'analyse.
10. Conservation du texte turc d'analyse.
11. Conservation du texte russe d'analyse.
12. Conservation du texte chinois d'analyse.
13. Conservation du texte italien d'analyse.
14. Conservation des sept libellés d'import.
15. Conservation du callback `onAnalyzeScreenNow`.
16. Conservation du callback `onPickImage`.
17. Vérification que les boutons restent dans le panneau existant.
18. Ajout du test des sept langues pour l'analyse.
19. Ajout du test des sept langues pour l'import.
20. Vérification que les permissions et les données de capture ne sont pas modifiées.

## État des validations

- Tests unitaires : ajoutés, non exécutés.
- Build, Lint, tests globaux et APK : non lancés.
- Actions GitHub : non déclenchées volontairement.
- Données, profils, sauvegardes et Supabase : non modifiés.
- Branche `main` : inchangée (`592b02bbe25cf575beaa6bb1983b6cbb95f3465a`).
- HEAD de la branche de travail : `ca886a271b0a0d5640d5e6d59fcaa64f99c61f83`.

## Suite

Groupe suivant : lots 1713–1732. Les validations globales et la génération APK restent différées jusqu'à la fin des chantiers.
