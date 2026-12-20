# Audit parallèle — lots 1333 à 1352

## Navigation accessible du tableau de bord

- Le titre dynamique du Coach est maintenant exposé comme un titre de section aux technologies d'assistance.
- Les en-têtes « Vue d'ensemble » et « Accès rapide » sont également marqués comme titres de navigation.
- Les cartes de raccourcis conservent leur rôle sémantique de bouton ajouté au groupe précédent.
- Aucun texte visible, callback, destination, nom d'alliance ou donnée de profil n'a été modifié.
- Le titre du Coach continue d'être calculé depuis le nom d'alliance du profil actif ; aucune valeur « YRo » n'est imposée.

## Portée et validation
- Modification limitée à `DashboardScreen.kt` : ajout des sémantiques Compose `heading()` sur trois niveaux de titre.
- Les couleurs saisonnières, le loup, la bannière prison et la grille responsive restent inchangés.
- Aucun test, build, Lint, APK ou workflow Actions exécuté ; validation globale différée à la fin des groupes.
- Aucun profil, contenu d'alliance ou fichier de sauvegarde modifié.
- Changements sur `android/rebuild-from-main` uniquement ; `main` reste intacte.
