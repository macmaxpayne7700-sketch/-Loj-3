# Audit parallèle — lots 1653–1672

Date : 15 décembre 2026  
Branche : `android/rebuild-from-main`

## Résultat

Le message d'accueil du tableau de bord est maintenant construit par une fonction dédiée, `dashboardWelcomeLabel(language, profileName)`.

Améliorations :
- le nom du profil est nettoyé (espaces en début/fin et espaces multiples, tabulations ou retours à la ligne) ;
- si le nom du profil est vide, l'interface affiche un accueil localisé au lieu d'un texte incomplet comme « Bienvenue, » ;
- les sept langues sont couvertes : français, anglais, allemand, turc, russe, chinois et italien ;
- le nom du profil reste affiché tel quel après normalisation lorsqu'il est renseigné.

Fichiers :
- `android/app/src/main/java/com/landsofjail/assistant/ui/DashboardWelcomeLabel.kt` (nouveau)
- `android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt` (utilise désormais la fonction dédiée)
- `android/app/src/test/java/com/landsofjail/assistant/ui/DashboardWelcomeLabelTest.kt` (nouveau)

## Contrôles effectués pour les 20 lots

1. Vérification du HEAD de la branche de travail.
2. Inspection du bloc d'accueil du tableau de bord.
3. Vérification de la source du nom de profil transmis à l'écran.
4. Repérage du risque d'un nom vide ou composé d'espaces.
5. Ajout d'une fonction dédiée au message d'accueil.
6. Normalisation des espaces de début et de fin.
7. Réduction des espaces multiples.
8. Normalisation des tabulations et retours à la ligne.
9. Conservation du nom utilisateur lorsqu'il est renseigné.
10. Ajout d'un accueil français de secours.
11. Ajout d'un accueil anglais de secours.
12. Ajout d'un accueil allemand de secours.
13. Ajout d'un accueil turc de secours.
14. Ajout d'un accueil russe de secours.
15. Ajout d'un accueil chinois de secours.
16. Ajout d'un accueil italien de secours.
17. Remplacement de l'ancien texte construit directement dans l'écran.
18. Ajout du test des sept langues avec nom renseigné.
19. Ajout de tests pour espaces, retours à la ligne et nom vide.
20. Vérification que le changement ne touche ni aux profils stockés ni à la sauvegarde.

## État des validations

- Tests unitaires : ajoutés, non exécutés conformément à la séquence convenue.
- Build, Lint, tests globaux et APK : non lancés.
- Actions GitHub : non déclenchées volontairement.
- Données utilisateur, profils, sauvegardes et Supabase : non modifiés.
- Branche `main` : inchangée (`592b02bbe25cf575beaa6bb1983b6cbb95f3465a`).
- HEAD de la branche de travail : `76f2938403dc88c6bbac03e84272c2507d5caf20`.

## Suite

Groupe suivant : lots 1673–1692. Les validations globales et la génération APK restent différées jusqu'à la fin des chantiers.
