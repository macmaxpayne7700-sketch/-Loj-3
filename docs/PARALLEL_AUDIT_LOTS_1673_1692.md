# Audit parallèle — lots 1673–1692

Date : 15 décembre 2026  
Branche : `android/rebuild-from-main`

## Résultat

Le titre du panneau « Capture & Détection » est maintenant centralisé dans `dashboardCaptureSetupTitle(language, permissionsGranted)`.

La fonction distingue les deux états déjà utilisés par l'écran :
- autorisations accordées : panneau « prêt » ;
- autorisations manquantes : configuration initiale requise.

Les textes existants sont conservés dans les sept langues, dont l'italien. La logique d'autorisation, les boutons, les couleurs et les conditions d'affichage n'ont pas été modifiés.

Fichiers :
- `android/app/src/main/java/com/landsofjail/assistant/ui/DashboardCaptureSetupTitle.kt` (nouveau)
- `android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt` (utilise la fonction dédiée)
- `android/app/src/test/java/com/landsofjail/assistant/ui/DashboardCaptureSetupTitleTest.kt` (nouveau)

## Contrôles effectués pour les 20 lots

1. Vérification du HEAD de la branche.
2. Inspection du panneau de capture et de détection.
3. Identification des deux états du titre.
4. Vérification du lien avec l'état de permission existant.
5. Extraction du titre « prêt ».
6. Extraction du titre « configuration requise ».
7. Conservation du texte français.
8. Conservation du texte anglais.
9. Conservation du texte allemand.
10. Conservation du texte turc.
11. Conservation du texte russe.
12. Conservation du texte chinois.
13. Conservation du texte italien.
14. Conservation de la distinction entre autorisations accordées et manquantes.
15. Conservation de la condition d'affichage existante.
16. Conservation des boutons d'autorisation et d'action.
17. Conservation des couleurs et styles existants.
18. Ajout du test des sept titres « prêts ».
19. Ajout du test des sept titres de configuration requise.
20. Vérification que le changement ne modifie ni permissions Android ni données utilisateur.

## État des validations

- Tests unitaires : ajoutés, non exécutés.
- Build, Lint, tests globaux et APK : non lancés.
- Actions GitHub : non déclenchées volontairement.
- Données, profils, sauvegardes et Supabase : non modifiés.
- Branche `main` : inchangée (`592b02bbe25cf575beaa6bb1983b6cbb95f3465a`).
- HEAD de la branche de travail : `6018755f43c66c84a4b99a564360aa786a1551bd`.

## Suite

Groupe suivant : lots 1693–1712. Les validations globales et la génération APK restent différées jusqu'à la fin des chantiers.
