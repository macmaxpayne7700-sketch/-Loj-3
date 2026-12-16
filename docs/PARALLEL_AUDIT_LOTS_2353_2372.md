# Groupe de lots 2353–2372 — fiabilité OCR des captures

Date : 16/12/2026  
Branche : android/rebuild-from-main  
Domaine : OCR local / fiches robots / extraction de puissance joueur.

## Travail réalisé

1. Vérification du chemin d'extraction dans LandsOfJailOcrParser.parseLocalOcrText().
2. Identification d'une collision : la règle globale powerRegex acceptait le libellé « Power » présent sur une fiche robot et pouvait enregistrer la puissance du robot comme puissance du joueur.
3. Ajout de containsKnownRobotIdentity(), qui détecte les identités robots du catalogue connu avec des frontières Unicode.
4. Exclusion des lignes de fiche robot de l'extraction directe de la puissance joueur.
5. Exclusion identique dans le fallback numérique compact, afin qu'une valeur telle que 900M ne réapparaisse pas comme puissance joueur après le premier filtre.
6. Conservation de l'extraction de la puissance robot explicitement libellée sur sa ligne.
7. Ajout de trois tests de non-régression : valeur robot entière, valeur robot abrégée, et puissance joueur sur une ligne distincte.

## Fichiers modifiés

- android/app/src/main/java/com/landsofjail/assistant/ocr/LandsOfJailOcrParser.kt
- android/app/src/test/java/com/landsofjail/assistant/ocr/LocalRobotOcrRegressionTest.kt
- docs/ROBOT_OCR_AUDIT.md

## Limites et validation différée

- Les tests ont été ajoutés mais NON EXÉCUTÉS.
- Aucun build, lint, workflow Actions ou APK n'a été lancé.
- Une capture réelle reste nécessaire pour vérifier les dispositions où la puissance joueur et une fiche robot partagent une même ligne OCR. Par prudence, cette ligne est ignorée pour la puissance joueur si une identité robot connue y figure.
- Les compétences/modules robots restent à traiter dans un lot distinct avec géométrie OCR vérifiée ; aucune donnée n'est inventée.
- Aucun compte, profil, fichier de capture utilisateur ou donnée cloud n'a été modifié.

## Suivi

- Groupe : 2353–2372 — correctif ciblé et documentation ajoutés.
- Validation finale : en attente.
- Branche principale main : conservée intacte.
