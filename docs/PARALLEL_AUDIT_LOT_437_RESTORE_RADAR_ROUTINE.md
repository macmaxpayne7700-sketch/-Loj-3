# Lot 437 — restauration de la routine Missions Radar

Date : 2026-12-14  
Branche : `android/rebuild-from-main`

## Comparaison ancien dépôt / Android

L'ancien composant web `OfflineRoutineView.tsx` définissait une tâche `radar_tasks` :
- intitulé Missions Radar ;
- durée par défaut de 360 minutes ;
- désactivée par défaut ;
- objectif : vider les tâches Radar avant la limite de stockage.

La routine Android contenait les récoltes, casernes, Alliance, VIP et bouclier, mais pas la tâche Radar.

## Correction

- Ajout de l'identifiant stable `radar` aux routines Android.
- Durée initiale : 360 minutes.
- Désactivée par défaut, afin de ne pas créer un rappel non demandé.
- Le décodeur de sauvegarde existant complète les états anciens avec les nouvelles valeurs par défaut ; les autres routines sauvegardées ne sont pas remplacées.

## Régression

`radarRoutineIsRestoredAsOptionalAndDisabledByDefault` vérifie le nom, la durée, l'état désactivé et l'absence d'échéance initiale.

## Validation / limites

Test écrit, non exécuté. Aucun build, workflow Actions ou APK. Le rappel Android et sa persistance seront validés au lot K ; aucune notification n'a été planifiée sur l'appareil dans ce lot.
