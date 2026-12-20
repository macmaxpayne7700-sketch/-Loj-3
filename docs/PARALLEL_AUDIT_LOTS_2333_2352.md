# Groupe 2333–2352 — libellé Coach localisé sans alliance

Date : 16 décembre 2026  
Branche : `android/rebuild-from-main`

## Constat

Le titre du Coach utilisait bien le nom d'alliance actif lorsqu'il était défini, mais le cas sans alliance affichait toujours le libellé anglais `Coach`, même lorsque l'application était configurée dans une autre langue.

## Modifications

- `dashboardCoachTitle` accepte maintenant un libellé de secours, avec `Coach` comme valeur par défaut pour préserver les appels existants.
- `DashboardScreen` transmet le libellé de secours localisé dans les sept langues : français, anglais, allemand, turc, russe, chinois et italien.
- Un nom d'alliance saisi reste prioritaire et conserve le format demandé, par exemple `YRo Coach`, `Wolf Coach` ou `ABC Coach`.
- Si le libellé localisé fourni est vide, le repli sûr reste `Coach`.

## Tests ajoutés

Dans `DashboardCoachTitleTest.kt` :
- validation des libellés de secours en plusieurs langues ;
- repli en cas de libellé vide ;
- vérification que le nom d'alliance reste prioritaire quelle que soit la langue.

## Périmètre et limites

- Fichiers : `DashboardCoachTitle.kt`, `DashboardScreen.kt`, `DashboardCoachTitleTest.kt`.
- Aucun changement des données du profil ni du choix d'alliance.
- Tests ajoutés mais non exécutés ; aucun build, compilation, lint, Actions ou APK lancé.
- La visualisation réelle sur appareil reste à vérifier lors de la campagne APK finale.
- `main` reste inchangée.

