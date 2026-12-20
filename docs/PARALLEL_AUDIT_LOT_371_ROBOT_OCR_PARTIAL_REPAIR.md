# Lot 371 — Réparation partielle du flux OCR local des robots

## Modifications enregistrées

Le parseur OCR local partage maintenant un catalogue restreint de noms déjà présents dans le classificateur d'écrans :
Musashimaru, Phantom Cat, Ranger, Infercore, Hercules, Halo, Light Cone, Atlax, Yokozuna, Bastion, Pluto, Dauntless, Valiant, Scorpio et l'alias Chat Fantôme.

Pour chaque nom reconnu :
- un robot est créé uniquement si son identité est reconnue explicitement ;
- le niveau n'est conservé que si un libellé de niveau et sa valeur figurent sur la même ligne OCR que le nom ;
- les alias sont fusionnés via `canonicalRobotIdentity` ;
- l'enregistrement reste marqué incertain, car puissance, rareté, bonus et compétences ne sont pas encore lus de façon fiable ;
- aucun nombre voisin ou libellé générique n'est attribué au robot.

Le résultat local `LocalOcrExtraction.robots` est maintenant transmis à `ScreenshotAnalysis.robots`. Le résumé de capture indique également le nombre de robots reconnus.

## Fichiers concernés

- `android/app/src/main/java/com/landsofjail/assistant/ocr/LandsOfJailOcrParser.kt`
- `android/app/src/main/java/com/landsofjail/assistant/ui/LandsOfJailApp.kt`
- `android/app/src/test/java/com/landsofjail/assistant/ocr/LocalRobotOcrRegressionTest.kt`

## Tests ajoutés, non exécutés

Les tests couvrent :
- nom connu + niveau explicite sur la même ligne ;
- refus d'associer le niveau de la ligne suivante ;
- absence de faux robot pour « Robot Center » et un nom inconnu ;
- fusion de l'alias Chat Fantôme / Phantom Cat ;
- absence d'invention de puissance, rareté ou compétences à partir de nombres voisins.

Aucun test Gradle, lint, build Android, GitHub Actions ou APK n'a été lancé. Les tests restent donc à exécuter dans le lot K.

## Limites encore ouvertes

Ce lot ne termine pas l'OCR robot. Il reste à obtenir des captures annotées représentatives et des libellés validés pour lire, sans mélange entre robots :
- puissance ;
- rareté ;
- bonus et modules ;
- compétences et niveaux de compétences ;
- libellés multilingues et disposition réelle des fiches.

Le rapprochement de portrait existant reste conservateur et indépendant : il refuse les correspondances faibles ou ambiguës. Aucun catalogue d'images n'a été inventé ni téléchargé.

## Statut

- Flux local nom/niveau explicite : code ajouté, tests écrits, non exécutés.
- Persistance vers la capture : code ajouté, non validé par exécution.
- OCR complet des statistiques et compétences : non terminé.
- Protection anti-mélange des champs : uniquement garantie pour cette extraction limitée ; validation visuelle complète encore nécessaire.
