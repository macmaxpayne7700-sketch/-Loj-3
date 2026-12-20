# Audit parallèle — lots 1373–1392

## Réalisation

- Les quatre cartes de statistiques du tableau de bord (Héros, Robots, Ressources et Captures) exposent maintenant une seule annonce d'accessibilité regroupant le libellé et la valeur, au format « Libellé : valeur ».
- Les descendants sémantiques de chaque carte sont fusionnés pour éviter une lecture fragmentée de l'icône, du nombre et du libellé.
- Les valeurs affichées restent celles du profil actif ; aucun calcul, aucune donnée métier et aucune action ne sont modifiés.
- La disposition 2 colonnes sur téléphone / 4 sur tablette, les couleurs saisonnières, la mascotte loup, le bandeau prison et le titre Coach dynamique restent inchangés.

## Contrôles

- Vérification du changement dans `DashboardScreen.kt` après commit effectuée.
- Aucun test automatisé, build, APK, Lint ou workflow GitHub Actions n'a été lancé : la validation globale reste prévue à la fin des lots.
- La branche `main` reste intacte.

## Commit

- Code : `68979535232b8857118fbc153a60b411981a817d`
