# Audit parallèle — lots 1613–1632

Date : 15 décembre 2026  
Branche : `android/rebuild-from-main`

## Résultat

Les libellés des boutons de détection du jeu ont été extraits dans une fonction dédiée et testable :
- `dashboardMonitoringActionLabel(language, isRunning = false)` pour démarrer la détection ;
- `dashboardMonitoringActionLabel(language, isRunning = true)` pour arrêter la détection.

Les textes existants sont conservés sans changement dans les sept langues : français, anglais, allemand, turc, russe, chinois et italien. Le bouton continue d'appeler exactement les mêmes callbacks et conserve la condition d'activation liée à l'autorisation Usage Access.

Fichiers modifiés :
- `android/app/src/main/java/com/landsofjail/assistant/ui/DashboardBannerTitle.kt`
- `android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt`
- `android/app/src/test/java/com/landsofjail/assistant/ui/DashboardBannerTitleTest.kt`

Deux tests supplémentaires vérifient chacun des sept libellés de démarrage et d'arrêt. Ils sont ajoutés mais non exécutés.

## Contrôles effectués pour les 20 lots

1. Vérification du HEAD de la branche de travail.
2. Contrôle du maintien de la branche principale.
3. Inspection des boutons de détection dans le tableau de bord.
4. Vérification de la condition `hasUsagePermission` pour démarrer.
5. Vérification de la conservation des callbacks de démarrage et d'arrêt.
6. Extraction du libellé de démarrage.
7. Extraction du libellé d'arrêt.
8. Conservation du texte français.
9. Conservation du texte anglais.
10. Conservation du texte allemand.
11. Conservation du texte turc.
12. Conservation du texte russe.
13. Conservation du texte chinois.
14. Conservation du texte italien.
15. Ajout du test des sept libellés de démarrage.
16. Ajout du test des sept libellés d'arrêt.
17. Vérification de la bannière prison et de son titre localisé.
18. Vérification du titre Coach dynamique à partir de l'alliance active.
19. Vérification des libellés accessibles des raccourcis et statistiques.
20. Vérification que les changements restent limités à l'interface et aux tests, sans toucher aux données.

## État des validations

- Tests unitaires : ajoutés, non exécutés.
- Build, Lint, tests globaux et APK : non lancés.
- Actions GitHub : non déclenchées volontairement.
- Données utilisateur, profils, sauvegardes et Supabase : non modifiés.
- Branche `main` : inchangée.

## Suite

Groupe suivant : lots 1633–1652. La validation globale et la génération APK restent différées jusqu'à la fin des chantiers.
