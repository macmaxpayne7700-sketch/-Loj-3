# Audit parallèle — lots 1213 à 1232

## Périmètre
Harmonisation et fiabilisation des couleurs saisonnières du tableau de bord et de l'icône de lancement.

## Réalisation
- Extraction de la palette d'accent saisonnière dans `ui/SeasonalTheme.kt`, avec une seule correspondance mois/couleur :
  - hiver (décembre–février) : bleu glacier `#60A5FA` ;
  - printemps (mars–mai) : vert `#4ADE80` ;
  - été (juin–août) : or `#FBBF24` ;
  - automne (septembre–novembre) : cuivre `#F97316`.
- Le thème Material 3 de l'application utilise désormais cette fonction centralisée plutôt qu'un `when` intégré à l'écran principal.
- Les mois hors plage 1–12 sont rejetés explicitement au lieu de retomber silencieusement sur la couleur d'automne.
- Ajout d'un test unitaire couvrant les 12 mois et les entrées invalides.
- Les fonds sombres saisonniers de l'icône restent cohérents et inchangés ; le mapping des alias de l'icône reste séparé et préservé.

## Contrôles
- Inspection statique du code effectuée.
- Tests ajoutés mais non exécutés.
- Aucun build, APK ou workflow Actions lancé ; la validation globale reste reportée jusqu'à la fin des groupes.

## Protection
- Modifications uniquement sur `android/rebuild-from-main`.
- Aucun changement sur `main`.
- Aucune donnée utilisateur, profil, sauvegarde, capture, compte ou session modifiée.

## État des lots
- 1213–1218 : palette saisonnière centralisée — réalisé.
- 1219–1226 : intégration de la palette au thème de l'application — réalisé.
- 1227–1232 : tests des 12 mois et des limites invalides — ajoutés, non exécutés.
