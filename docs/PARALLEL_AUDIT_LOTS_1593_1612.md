# Audit parallèle — lots 1593–1612

Date : 15 décembre 2026  
Branche : `android/rebuild-from-main`

## Résultat

La hauteur responsive de la bannière inférieure du tableau de bord a été extraite dans une fonction testable. Le comportement visuel reste identique :
- largeur disponible inférieure à 720 dp : 112 dp ;
- largeur disponible à partir de 720 dp : 144 dp.

La bannière conserve son illustration décorative de prison, son recadrage, son dégradé sombre et son titre localisé. Aucun château ni changement d'identité graphique n'a été introduit.

Fichiers modifiés :
- `android/app/src/main/java/com/landsofjail/assistant/ui/DashboardBannerTitle.kt`
- `android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt`
- `android/app/src/test/java/com/landsofjail/assistant/ui/DashboardBannerTitleTest.kt`

Trois tests supplémentaires couvrent les largeurs téléphone, la limite tablette de 720 dp et les valeurs nulles/négatives. Les tests sont ajoutés mais non exécutés.

## Contrôles effectués pour les 20 lots

1. Vérification du HEAD de la branche de travail.
2. Vérification de la branche principale.
3. Confirmation que `main` reste inchangée.
4. Inspection de la zone de bannière du tableau de bord.
5. Contrôle du visuel décoratif de prison et du recadrage.
6. Contrôle du dégradé sombre au-dessus de l'image.
7. Contrôle du titre de bannière localisé.
8. Vérification des sept langues (FR, EN, DE, TR, RU, ZH, IT).
9. Extraction de la règle de hauteur responsive.
10. Conservation du seuil existant de 720 dp.
11. Conservation de la hauteur compacte de 112 dp.
12. Conservation de la hauteur tablette de 144 dp.
13. Remplacement de la règle inline par la fonction testable.
14. Ajout du test téléphone compact.
15. Ajout du test à la largeur exacte du breakpoint tablette.
16. Ajout du test au-dessus du breakpoint.
17. Ajout du test largeur nulle.
18. Ajout du test largeur négative.
19. Contrôle de non-régression du titre dynamique Coach et de l'alliance active.
20. Contrôle que les changements restent limités à l'affichage et aux tests, sans toucher aux données.

## État des validations

- Tests unitaires : ajoutés, non exécutés.
- Build, Lint, tests globaux et APK : non lancés.
- Actions GitHub : non déclenchées volontairement.
- Données utilisateur, profils, sauvegardes et Supabase : non modifiés.
- Branche `main` : inchangée.

## Suite

Groupe suivant : lots 1613–1632. La validation globale et la génération APK restent différées jusqu'à la fin des chantiers.
