# Audit parallèle — lots 1273 à 1292

## Objectif
Améliorer la tenue de l'en-tête d'accueil sur les téléphones étroits et avec les noms de profil longs, sans réduire la visibilité de la mascotte ni modifier les informations affichées.

## Modification
Dans `DashboardScreen.kt` :
- La colonne de texte de l'en-tête Coach utilise désormais l'espace horizontal restant avec `Modifier.weight(1f)`.
- Le titre « YRo Coach » reste sur une ligne et applique une ellipse si l'espace est insuffisant.
- Le message de bienvenue accepte deux lignes et applique une ellipse si le nom reste trop long.
- Le slogan accepte également deux lignes avec débordement maîtrisé.
- La mascotte loup, sa taille, les couleurs saisonnières et la disposition générale sont conservées.

## Contrôle de périmètre
- Aucun changement des raccourcis, statistiques, données ou actions.
- Aucun changement aux profils, sauvegardes, imports/exports ou services cloud.
- Aucun changement à la bannière prison et à l'icône de l'application.

## Validation différée
- Aucun test, build, Lint ou APK exécuté/généré.
- Aucun workflow GitHub Actions déclenché.
- Validation globale réservée à la phase finale des lots.
- Modifications uniquement sur `android/rebuild-from-main`; `main` reste intacte.
