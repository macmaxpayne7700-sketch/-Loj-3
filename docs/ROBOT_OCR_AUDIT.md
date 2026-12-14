# Lot 52 — audit de l’OCR des robots

Date : 14/12/2026
Branche : `android/rebuild-from-main`
Statut général : **AUDITÉ — écart fonctionnel confirmé ; correctif non encore implémenté.**

## Périmètre inspecté
- `android/app/src/main/java/com/landsofjail/assistant/ocr/LandsOfJailOcrParser.kt`
- `android/app/src/main/java/com/landsofjail/assistant/ocr/ScreenRecognitionEngine.kt`
- `android/app/src/main/java/com/landsofjail/assistant/ocr/RobotPortraitMatcher.kt`
- `android/app/src/main/java/com/landsofjail/assistant/model/GameModels.kt`
- `android/app/src/main/java/com/landsofjail/assistant/ui/RobotsScreen.kt`
- Tests : `OcrCategoryRoutingTest.kt`, `ScreenRecognitionEngineTest.kt`, `RobotPortraitMatcherTest.kt`, `RobotRecordMergeTest.kt`.

## Constat vérifié
1. **Classification d’écran présente** : `ScreenRecognitionEngine` classe des identités connues (ex. Yokozuna) dans la catégorie `robots`. Les tests distinguent correctement un profil robot d’un simple écran Robot Center / Robot Upgrade.
2. **Extraction locale partielle présente** : `LandsOfJailOcrParser.parseLocalOcrText()` reconnaît les noms d'un catalogue restreint et extrait le niveau uniquement s'il figure explicitement sur la même ligne. Il crée alors un `RobotRecord` marqué incertain. Il n'extrait toujours pas puissance, rareté, bonus/modules ni compétences. Les tests `LocalRobotOcrRegressionTest` couvrent le niveau sur la même ligne, le refus d'emprunter le niveau de la ligne suivante, les faux positifs génériques, les alias et l'absence de statistiques inventées.
3. **Modèle déjà disponible** : `RobotRecord` contient nom, niveau, puissance, rareté, compétences, incertitude et motif. `RobotSkill` contient nom, niveau, description et incertitude.
4. **Écran manuel présent** : `RobotsScreen` permet ajouter/modifier/supprimer une fiche et éditer compétences, mais cela ne remplace pas l’import OCR.
5. **Fusion protectrice présente** : `mergeRobotRecords()` et ses tests préservent les valeurs manuelles fiables, complètent les champs manquants et acceptent une observation fiable pour corriger une ancienne valeur incertaine.
6. **Portrait séparé et prudent** : `RobotPortraitMatcher` compare un crop à des modèles locaux vérifiés, exige un seuil de similarité et une marge sur le second candidat. Un portrait ne doit jamais fournir niveau, rareté, puissance ou compétences.

## Décision technique
- Garder le classificateur d’écran, le modèle, l’éditeur manuel, la fusion et le matcher de portrait.
- Ajouter un extracteur dédié robot, appelé seulement lorsque la catégorie est `robots`.
- Ne jamais attribuer un niveau ou une puissance sur la seule proximité de lignes sans association fiable à une fiche/zone OCR.
- Extraire nom, niveau, puissance, rareté et compétences uniquement depuis des libellés explicites ou une géométrie OCR vérifiée ; chaque champ ambigu reste incertain et soumis à confirmation.
- Préserver les valeurs manuelles par `mergeRobotRecords()`.
- Prévoir tests unitaires : fiches complètes, champs manquants, niveaux ambigus (O/0, I/1), nombres abrégés, plusieurs robots sur une capture, compétences multilignes, écran Robot Center/Upgrade, alias, portrait ambigu, et non-écrasement des valeurs manuelles.
- Vérifier le branchement UI/import et la persistance multi-profils avant de déclarer la fonctionnalité restaurée.

## Statuts
- Classification écran robot : **CODE PRÉSENT**.
- Modèle `RobotRecord` / `RobotSkill` : **CODE PRÉSENT**.
- Édition manuelle : **CODE PRÉSENT**.
- Fusion prudente : **CODE PRÉSENT** (tests écrits, non exécutés pendant ce lot).
- Extraction OCR locale : **PARTIELLE — nom et niveau explicite sur la même ligne uniquement**. Puissance, rareté, bonus/modules et compétences : **À FAIRE**.
- Validation par corpus de captures réelles : **À FAIRE**.
- Exécution des tests/build/Actions : **NON EXÉCUTÉE** (quota conservé).
- Données joueurs, comptes, secrets et sauvegardes : **NON MODIFIÉS**.

## Prochaine étape
Implémenter l’extracteur robot dans un lot séparé après vérification du flux d’import de capture et du modèle de persistance. Ne pas inventer un catalogue de robots, de raretés ou de compétences à partir de textes non vérifiés.
