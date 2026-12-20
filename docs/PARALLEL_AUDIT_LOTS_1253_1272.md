# Audit parallèle — lots 1253 à 1272

## Objectif
Harmoniser les surfaces des cartes du tableau de bord afin que l'accueil, la puissance du compte, les statistiques et les raccourcis donnent une impression visuelle cohérente, tout en conservant la palette saisonnière validée.

## Modifications
Dans `DashboardScreen.kt` :
- Harmonisation des cartes principales, de puissance, des statistiques et des raccourcis sur une élévation de 3 dp.
- Harmonisation de leur contour avec l'accent saisonnier à 22 % d'opacité.
- Les icônes des raccourcis utilisent désormais le conteneur de couleur primaire et sa couleur de contenu associée, pour une hiérarchie visuelle plus cohérente avec l'accent saisonnier.
- Les tailles, dispositions adaptatives, textes, actions des raccourcis, mascotte loup et bannière prison restent inchangés.

## Contrôles de périmètre
- Aucun changement des données du compte, des profils, des imports/exports ou des sauvegardes.
- Aucune modification de Supabase ou des autorisations Android.
- Les seuils de disposition téléphone/tablette et la palette saisonnière restent inchangés.

## Validation différée
- Aucun test, build, Lint ou APK exécuté/généré.
- Aucun workflow GitHub Actions déclenché.
- Les vérifications globales restent réservées à la phase finale prévue après les lots.
- Modifications réalisées uniquement sur `android/rebuild-from-main`; `main` reste intacte.
