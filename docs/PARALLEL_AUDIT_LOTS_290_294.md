# Lots 290 à 294 — réponses Alliance obsolètes et registre d'état

Branche : `android/rebuild-from-main`
Commits code : `933d5b12a7bfc7136f14b41b874d13e3d1b22373`, `d3678eae66aadd93fafba5a7047a251df54bfccd`.
Fichier modifié : `android/app/src/main/java/com/landsofjail/assistant/ui/AllianceScreenRestored.kt`.
Audit statique ; aucun test/build/Actions/APK exécuté.

## Lot 290 — rafraîchissement Alliance après changement d'identité
**FAIT — CODE MODIFIÉ, NON EXÉCUTÉ.**

Le `LaunchedEffect(linkedAllianceId, cloudUserId)` est annulé lorsque l'alliance liée ou le compte cloud change. Avant correction, une requête réseau commencée sous l'ancienne identité pouvait revenir tard et modifier les états Compose après le reset de l'écran.

Ajout d'un wrapper local `guardedFetch` : il attend le résultat du repository puis appelle `currentCoroutineContext().ensureActive()` avant de laisser le résultat modifier l'UI. Les chargements du rang, du roster, des annonces, des demandes, des vérifications et des notifications du chargement initial passent par ce contrôle.

## Lot 291 — branche sans alliance liée
**FAIT — CODE MODIFIÉ, NON EXÉCUTÉ.**

La récupération des adhésions et demandes personnelles, lorsque `linkedAllianceId` est vide, utilise également `guardedFetch`. Une réponse d'un ancien compte annulé ne doit donc plus repeupler ces deux listes après le changement de compte.

## Lot 292 — limite des actions manuelles
**PARTIEL — RESTE À FAIRE.**

Les boutons et actions manuels utilisant `rememberCoroutineScope().launch` ne sont pas tous couverts par ce wrapper. Ils capturent parfois `linkedAllianceId` puis actualisent des états après plusieurs appels. Il reste à ajouter une clé d'identité/génération partagée à ces actions, notamment publication d'annonce, modération des demandes, rangs et transfert R5.

Ne pas considérer le problème de course Alliance comme entièrement résolu.

## Lot 293 — tests nécessaires
**NON EXÉCUTÉ.**

Tests déterministes à ajouter :
- alliance A → B pendant le chargement du rang ;
- A → B pendant chargement du roster/messages ;
- compte cloud X → Y sans changer l'alliance ;
- retour tardif d'une requête après annulation ;
- alliance vide puis connexion d'un compte ;
- actions manuelles en cours lors d'un changement d'identité.

Les tests existants de permissions, navigation et récupération d'adhésion ne prouvent pas ces courses. Aucun test n'a été exécuté.

## Lot 294 — état consolidé des priorités
- **P0 transfert :** inbox plus stricte après commit `b44b877`; ZIP toujours en mémoire ; transfert appareil non validé.
- **P0 stabilité :** protections Android présentes mais matrice appareils/permissions non exécutée.
- **Alliance :** chargement initial protégé contre résultats périmés ; actions manuelles encore à couvrir ; départ/exclusion et migrations distantes non finalisés.
- **OCR robots :** extraction statistique absente, corpus anonymisé requis.
- **Coach :** objectifs manuels et coûts présents ; recommandations globales et personnalisation combat à compléter.
- **CI :** garde stricte de présence des résultats unitaires ajoutée ; non exécutée ; instrumentés absents du workflow.
- **Final K/N :** toujours réservé ; aucun build ni quota Actions consommé.

Aucune donnée joueur, compte, jeton, alliance distante ou migration Supabase modifiée. `main` intacte.
