# Lots 1093–1112 — tableau de bord et icône Android

Branche : `android/rebuild-from-main`  
Périmètre : présentation du tableau de bord, cohérence des ressources visuelles et icône de lancement.

## Corrections intégrées

### Résumé de puissance sur le tableau de bord
- Ajout d'une carte de synthèse immédiatement sous l'accueil du tableau de bord.
- Affiche la puissance du profil à partir de `currentPower.puissanceTotaleTexte`.
- Affiche le niveau Prison / QG uniquement lorsqu'il est renseigné.
- Si la mesure est marquée incertaine, affiche un indicateur « À vérifier » et permet d'ouvrir l'historique pour revoir les captures.
- Les libellés sont traduits dans les six langues déjà utilisées par le tableau de bord.
- Aucun chiffre n'est calculé ou inventé : les valeurs affichées proviennent du profil courant.

## Audit de l'icône Android

- Le manifeste utilise les alias saisonniers `MainActivityWinter`, `MainActivitySpring`, `MainActivitySummer` et `MainActivityAutumn`.
- Un seul alias est activé par défaut : l'hiver.
- Chaque alias pointe vers sa ressource adaptative `@mipmap/ic_launcher_<season>`.
- Les ressources de premier plan utilisent le même emblème de loup ; les accents saisonniers varient sans changer l'identité visuelle.
- `SeasonalLauncherIconTest` couvre les douze mois et leur association aux quatre saisons.
- La carte d'accueil du tableau de bord utilise déjà le visuel du loup (`R.drawable.ic_launcher`).
- La bannière inférieure utilise déjà `R.drawable.bg_prison_banner`, avec une prison / des barreaux et des miradors, pas un château.

## Éléments à poursuivre

- Revoir la hiérarchie visuelle globale : rendre le bloc d'accueil, les indicateurs, les raccourcis et les actions de capture plus cohérents avec le visuel de référence choisi.
- Vérifier les proportions et la lisibilité du tableau de bord sur téléphone compact, téléphone large et tablette.
- Prévoir un contrôle visuel des quatre icônes saisonnières sur lanceur Android réel ; la présence des ressources et le test de mapping ne remplacent pas cette vérification.
- Vérifier que l'icône monochrome adaptative reste lisible sur les lanceurs qui l'utilisent.
- Conserver le loup et l'univers prison comme identité permanente ; seules les couleurs / décorations saisonnières changent.

## Vérification et limites

- Contrôle statique des sources et ressources effectué.
- Aucun build, test automatisé, Lint, workflow Actions ou APK lancé, conformément à la consigne de regrouper les changements avant la validation finale.
- Aucun test visuel sur appareil n'a été effectué.
- La branche `main` n'a pas été modifiée.
