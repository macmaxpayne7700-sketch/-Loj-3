# Lot 419 — Robot OCR: observations répétées

## Correction intégrée

Le parseur local ne conservait que la première ligne contenant une identité de robot connue. Une deuxième ligne qui répétait explicitement le même nom et portait une statistique étiquetée était donc écartée.

Le parseur collecte désormais les observations nommées répétées, puis les fusionne avec `mergeRobotRecords` :
- les champs absents de la première observation peuvent être complétés par une observation ultérieure du même robot ;
- les valeurs déjà présentes et incertaines ne sont pas remplacées arbitrairement par une autre valeur incertaine ;
- une ligne de statistique sans identité de robot reste ignorée ;
- les alias connus continuent d'être normalisés et fusionnés ;
- tous les robots issus de cette extraction locale restent explicitement marqués à vérifier, y compris si l'observation ne contient que le nom ;
- le robot reste marqué incertain après OCR, même si certains champs ont été extraits.

## Régression ajoutée

`LocalRobotOcrRegressionTest` couvre une première ligne avec identité/niveau, une seconde ligne répétant l'identité avec puissance/rareté, puis une ligne isolée « Power » qui ne doit pas être associée au robot.

## Limites non levées

Cette correction ne reconstitue pas la géométrie des blocs OCR. Elle ne permet pas de distinguer deux cartes visuellement séparées portant le même nom dans une capture composite. Les compétences, bonus/modules et portraits restent à traiter séparément. Les tests sont écrits mais non exécutés ; aucun build, workflow Actions ou APK n'a été lancé.
