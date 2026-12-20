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
1. `analyzeSingleUriInternal()` tente d'abord le chemin serveur via `GeminiAssistantRepository.analyzeSharedScreenshot()`. Si le serveur répond correctement, son `AnalyzeWrapper.analysis` est décodé directement en `ScreenshotAnalysis`, y compris son champ `robots`.
2. Le prompt vision de `server.ts` demande explicitement les robots visibles (nom, niveau, puissance/rareté, compétences/bonus), interdit de les confondre avec les héros et exige `robots: []` si aucun robot n'est visible. Le schéma JSON serveur expose aussi ces champs.
3. **Fallback local partiel** : si l'appel serveur échoue, `analyzeSingleUriInternal()` exécute `recognizeBitmap()` puis `parseLocalOcrText()`. La liste `LocalOcrExtraction.robots` est transmise à `ScreenshotAnalysis.robots` ; les identités connues et le niveau explicitement présent sur la même ligne peuvent donc atteindre la revue. Les autres statistiques restent absentes et incertaines.
4. La boîte de revue initialise `reviewRobots = analysis.robots`. Elle affiche donc normalement « Aucun robot détecté automatiquement » et permet un ajout manuel, puis l'édition nom/niveau/puissance/rareté/compétences.
5. À la confirmation, `review.copy(robots = reviewRobots...)` injecte les robots révisés dans l'analyse ; `mergeNewAnalysis()` les fusionne avec `mergeRobotRecords()`.
6. Le snapshot de profil inclut `robots`; le profil actif est donc déjà le point de persistance à alimenter. La navigation `RobotsScreenExtracted` reçoit ce même état.

## Point de vigilance supplémentaire
**État corrigé après vérification du code actuel :** la confirmation de la revue appelle désormais `preserveRobotReviewUncertainty()`, définie dans `GameModels.kt`. Cette fonction conserve `robot.incertain`, les drapeaux `RobotSkill.incertain`, et maintient l'incertitude si le niveau ou une compétence est manquant/inconnu. Elle préserve aussi une raison d'incertitude existante ou en fournit une. Le défaut décrit dans la version initiale de cet audit est donc déjà corrigé dans la branche ; ne pas le réimplémenter.

## Décision de raccordement
- Le nouvel extracteur doit produire `List<RobotRecord>` dans `LocalOcrExtraction`.
- `analyzeSingleUriInternal()` doit placer cette liste dans `ScreenshotAnalysis.robots`.
- La revue existante doit rester le sas de confirmation ; aucune écriture directe du résultat OCR non confirmé dans le profil.
- **CODE PRÉSENT** — la confirmation appelle `preserveRobotReviewUncertainty()` et conserve les incertitudes indépendantes du robot et de ses compétences.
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
- Extraction robot via serveur : **CODE PRÉSENT**, à valider avec corpus réel et contrôles de réponse.
- Extraction robot via fallback OCR local : **PARTIELLE / CODE PRÉSENT** (nom + niveau même ligne) ; autres champs **À FAIRE**.
- Persistance `robots` dans le profil : **CODE PRÉSENT**.
- Revue manuelle : **CODE PRÉSENT** ; conservation des incertitudes vérifiée statiquement via `preserveRobotReviewUncertainty()`. Tests ciblés à exécuter au lot K.
- Tests : **À ÉCRIRE / NON EXÉCUTÉS**.
- Build, APK, Actions, capture réelle : **NON EXÉCUTÉS**.
- Données joueurs, comptes, secrets et sauvegardes : **NON MODIFIÉS**.


## Lot 47 — vérification de la conservation des incertitudes (14/12/2026)

Le point de vigilance historique ci-dessus a été recontrôlé dans le code courant.

- **FAIT** — la boîte de revue utilise `reviewRobots.map(::preserveRobotReviewUncertainty)`.
- **FAIT** — la fonction conserve le drapeau global `robot.incertain`, chaque `RobotSkill.incertain`, les champs niveau manquants/inconnus et la raison existante.
- **FAIT** — le contrôle de confirmation ne transforme pas à lui seul un OCR incertain en fiche fiable.
- **À FAIRE** — ajouter/compléter les tests unitaires directs pour les incertitudes indépendantes du robot et des compétences, puis exécuter au lot K.
- **NON EXÉCUTÉ** — aucun test, lint, build, workflow Actions ou APK lancé.
- **NON MODIFIÉ** — aucune donnée joueur, compte, sauvegarde, secret ou donnée Supabase modifié.
