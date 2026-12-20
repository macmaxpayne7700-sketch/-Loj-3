# Audit parallèle — lots 1393–1412

## Objectif
Finaliser un point de cohérence visuelle et d'accessibilité du tableau de bord sans modifier les données des profils ni les fonctions de jeu.

## Réalisations
- Le titre superposé à la bannière de prison est maintenant traduit selon la langue active de l'application.
- Les six langues prises en charge sont couvertes : français, anglais, allemand, turc, russe et chinois.
- La traduction est isolée dans `DashboardBannerTitle.kt`, avec une fonction exhaustive sur `AppLanguage`.
- `DashboardScreen.kt` utilise désormais ce titre localisé au lieu d'une chaîne anglaise fixe.
- Ajout de `DashboardBannerTitleTest.kt` pour vérifier les six libellés.

## Éléments préservés
- Bannière représentant une prison, avec grilles et miradors ; aucun château.
- Mascotte loup du Coach.
- Titre du Coach construit depuis le nom de l'alliance du profil actif ; aucun nom d'alliance codé en dur.
- Palette saisonnière et mise en page responsive.
- Actions des raccourcis et données affichées.

## Vérification et limites
- Vérification du contenu des fichiers modifiés et du test ajouté effectuée via GitHub.
- Tests ajoutés mais **non exécutés**.
- Aucun build, APK, test global, Lint ou workflow GitHub Actions lancé, conformément à la consigne de regrouper la validation finale.
- Branche `main` laissée intacte.
