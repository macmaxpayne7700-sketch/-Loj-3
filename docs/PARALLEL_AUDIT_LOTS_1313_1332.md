# Audit parallèle — lots 1313 à 1332

## Accessibilité des raccourcis du tableau de bord

- Les cartes de raccourcis conservent leur zone cliquable et leurs actions existantes.
- Leur modificateur Compose `clickable` déclare maintenant explicitement `Role.Button`, afin d'exposer une sémantique de bouton aux technologies d'assistance.
- Le contenu textuel des cartes (titre et description) reste disponible ; les icônes décoratives restent sans description redondante.
- La hauteur minimale de 144 dp, la grille adaptative, les couleurs saisonnières, le loup du Coach et la bannière prison sont conservés.
- Le titre du Coach continue d'utiliser `allianceName` du profil actif via `dashboardCoachTitle` : aucun nom d'alliance n'est codé en dur. Une modification du nom enregistré se reflète à la recomposition du tableau de bord.

## Périmètre et validation
- Modification limitée à `DashboardScreen.kt` : import de `Role` et rôle sémantique sur les cartes de raccourcis.
- Aucun changement des callbacks, des données de profil, des alliances ou des sauvegardes.
- Aucun test, build, Lint, APK ou workflow Actions exécuté ; validation globale différée jusqu'à la fin des groupes.
- Changements sur `android/rebuild-from-main` uniquement ; la branche `main` reste intacte.
