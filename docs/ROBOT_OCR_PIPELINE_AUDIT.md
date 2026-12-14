# Lot 53 — flux de capture, revue et persistance des robots

Date : 14/12/2026
Branche : `android/rebuild-from-main`
Statut : **AUDITÉ — raccordement identifié ; aucun correctif applicatif dans ce lot.**

## Fichiers inspectés
- `ui/LandsOfJailApp.kt`
- `model/GameModels.kt`
- `model/ProgressionPlayerProfile.kt`
- `ui/RobotsScreen.kt`
- `ocr/LandsOfJailOcrParser.kt`
- `data/PlayerProfileBackupArchive.kt` (audit complémentaire déjà tracé aux lots 48–51).

## Flux actuel vérifié
1. `analyzeSingleUriInternal()` copie/ouvre la capture, exécute `recognizeBitmap()`, puis `parseLocalOcrText()`.
2. Il construit ensuite `ScreenshotAnalysis` avec type, résumé, puissance, ressources, héros et éléments incertains.
3. **Le constructeur n'affecte pas `robots`** : le champ reste à sa valeur par défaut `emptyList()`. Ainsi, malgré le libellé de catégorie `robots`, aucune fiche robot locale n'est produite ni transmise à la revue.
4. La boîte de revue initialise `reviewRobots = analysis.robots`. Elle affiche donc normalement « Aucun robot détecté automatiquement » et permet un ajout manuel, puis l'édition nom/niveau/puissance/rareté/compétences.
5. À la confirmation, `review.copy(robots = reviewRobots...)` injecte les robots révisés dans l'analyse ; `mergeNewAnalysis()` les fusionne avec `mergeRobotRecords()`.
6. Le snapshot de profil inclut `robots`; le profil actif est donc déjà le point de persistance à alimenter. La navigation `RobotsScreenExtracted` reçoit ce même état.

## Point de vigilance supplémentaire
Dans la confirmation, `robot.copy(incertain = robot.niveau.isNullOrBlank() || ...)` recalcule le drapeau global à partir du niveau et des niveaux de compétences. Cette expression ne conserve pas explicitement un `robot.incertain` déjà vrai ni les drapeaux `RobotSkill.incertain`. Avant de brancher le nouvel extracteur, il faudra définir une règle claire : confirmation manuelle explicite d'un champ peut lever son incertitude, mais la simple présence d'autres champs remplis ne doit pas blanchir une incertitude indépendante. Le motif d'incertitude doit être conservé/actualisé de façon cohérente.

## Décision de raccordement
- Le nouvel extracteur doit produire `List<RobotRecord>` dans `LocalOcrExtraction`.
- `analyzeSingleUriInternal()` doit placer cette liste dans `ScreenshotAnalysis.robots`.
- La revue existante doit rester le sas de confirmation ; aucune écriture directe du résultat OCR non confirmé dans le profil.
- La confirmation doit normaliser et valider les champs sans supprimer les drapeaux d'incertitude indépendants.
- `mergeRobotRecords()` reste la fusion centrale afin de protéger les données manuelles déjà fiables.
- La persistance par profil et l'archive ZIP existantes doivent être conservées ; les tests devront vérifier export/import et changement de profil.

## Tests à ajouter avant validation
- Une capture classée `robots` transmet effectivement une liste de fiches à la revue.
- Aucune fiche n'est créée pour un écran Robot Center/Robot Upgrade.
- Annuler la revue n'altère pas le profil ; confirmer ajoute/fusionne dans le profil actif uniquement.
- Les valeurs manuelles fiables restent prioritaires.
- Une incertitude sur rareté/puissance/compétence ne disparaît pas parce que le niveau principal est renseigné.
- Le changement de profil pendant une revue reste bloqué ; aucune fiche ne fuit vers le profil suivant.
- Export/import ZIP conserve les robots et leurs compétences.

## Statuts
- Flux capture → OCR → analyse → revue → profil : **AUDITÉ**.
- Raccordement OCR robot dans `ScreenshotAnalysis` : **ABSENT / À FAIRE**.
- Persistance `robots` dans le profil : **CODE PRÉSENT**.
- Revue manuelle : **CODE PRÉSENT**, à renforcer pour préserver les incertitudes.
- Tests : **À ÉCRIRE / NON EXÉCUTÉS**.
- Build, APK, Actions, capture réelle : **NON EXÉCUTÉS**.
- Données joueurs, comptes, secrets et sauvegardes : **NON MODIFIÉS**.
