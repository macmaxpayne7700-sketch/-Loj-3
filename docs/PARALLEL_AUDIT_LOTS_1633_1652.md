# Audit parallèle — lots 1633–1652

Date : 15 décembre 2026  
Branche : `android/rebuild-from-main`

## Résultat

Le panneau d'autorisations du tableau de bord utilise désormais une fonction dédiée pour afficher l'état de l'autorisation « Accès aux statistiques d'utilisation » :
- `dashboardUsageAccessStatusLabel(language, granted = false)` indique que l'autorisation est requise ;
- `dashboardUsageAccessStatusLabel(language, granted = true)` indique qu'elle est accordée.

Les libellés existants sont conservés dans les sept langues : français, anglais, allemand, turc, russe, chinois et italien. Les couleurs d'état, la condition d'affichage, le bouton d'ouverture des paramètres Android et les contrôles d'autorisation restent inchangés.

Fichiers modifiés :
- `android/app/src/main/java/com/landsofjail/assistant/ui/DashboardBannerTitle.kt`
- `android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt`
- `android/app/src/test/java/com/landsofjail/assistant/ui/DashboardBannerTitleTest.kt`

Deux tests couvrent les 14 libellés (état requis et état accordé). Une vérification a également permis d'aligner l'assertion turque sur le texte exact conservé dans l'interface.

## Contrôles effectués pour les 20 lots

1. Vérification du HEAD de la branche de travail.
2. Inspection du panneau des autorisations.
3. Vérification de la condition d'affichage du panneau.
4. Vérification de la condition `hasUsagePermission`.
5. Extraction du libellé d'autorisation requise.
6. Extraction du libellé d'autorisation accordée.
7. Conservation du texte français.
8. Conservation du texte anglais.
9. Conservation du texte allemand.
10. Conservation du texte turc.
11. Conservation du texte russe.
12. Conservation du texte chinois.
13. Conservation du texte italien.
14. Conservation des couleurs d'état (ambre / vert).
15. Conservation du bouton ouvrant les paramètres Android.
16. Ajout du test des sept libellés « requis ».
17. Ajout du test des sept libellés « accordés ».
18. Vérification de cohérence de l'assertion turque.
19. Vérification de la continuité des libellés Coach et de la bannière prison.
20. Vérification que les changements restent limités à l'interface et aux tests.

## État des validations

- Tests unitaires : ajoutés, non exécutés.
- Build, Lint, tests globaux et APK : non lancés.
- Actions GitHub : non déclenchées volontairement.
- Données utilisateur, profils, sauvegardes et Supabase : non modifiés.
- Branche `main` : inchangée.

## Suite

Groupe suivant : lots 1653–1672. La validation globale et la génération APK restent différées jusqu'à la fin des chantiers.
