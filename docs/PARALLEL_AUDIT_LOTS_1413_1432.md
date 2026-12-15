# Audit parallèle — lots 1413–1432

## Objectif
Améliorer l'affichage du titre traduit sur la bannière de prison, en particulier sur les téléphones étroits et avec les langues dont le libellé est plus long.

## Réalisation
- Le titre de bannière occupe maintenant la largeur disponible, en conservant une marge horizontale.
- Le texte est centré et peut utiliser jusqu'à deux lignes.
- Une ellipse est prévue si le titre dépasse malgré tout l'espace disponible.
- Le titre est identifié comme en-tête pour les technologies d'assistance.
- Le style blanc gras et la typographie du thème sont conservés.

## Continuité fonctionnelle et visuelle
- Le texte reste fourni par `dashboardBannerTitle(currentLang)` et donc traduit dans les six langues.
- La bannière conserve l'illustration de prison, les grilles, les miradors et le dégradé sombre.
- Aucun changement au loup du Coach, au nom d'alliance dynamique, aux couleurs saisonnières, aux données du profil ou aux actions des raccourcis.

## Vérification et limites
- Modification du composable de bannière vérifiée sur la branche de travail.
- Les tests existants de traduction des six libellés restent présents.
- Aucun nouveau test automatisé spécifique à la mesure réelle du texte Compose : celle-ci dépend du rendu et des dimensions de l'appareil.
- Aucun test, build, APK, Lint ou workflow GitHub Actions exécuté ; la validation globale reste réservée à la fin des lots.
- La branche `main` n'est pas modifiée.
