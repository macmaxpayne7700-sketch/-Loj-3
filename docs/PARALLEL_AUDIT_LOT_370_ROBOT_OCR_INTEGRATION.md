# Lot 370 — constat d'intégration OCR robot

Branche contrôlée : `android/rebuild-from-main`
Tête contrôlée : `49cfc6657e400a549bb2966438a8780bb7ada176`

## Constat source

- `ScreenshotAnalysis` possède déjà un champ `robots: List<RobotRecord>`.
- `LocalOcrExtraction` ne possède pas de champ robots.
- `LandsOfJailOcrParser.parseLocalOcrText()` ne construit aucun `RobotRecord`.
- Dans le fallback local de `analyzeSingleUriInternal()`, le constructeur `ScreenshotAnalysis` copie puissance, ressources, héros et champs incertains, mais ne transmet aucun robot.
- L'écran de revue expose l'ajout manuel de robots, mais cela ne remplace pas l'extraction OCR locale.

## Impact

Même si l'OCR local lit correctement une capture de robot, le chemin de secours ne peut pas produire de robot dans l'analyse persistée. Ce n'est pas seulement un problème de dictionnaire : il manque un champ dans le résultat local et son raccordement au modèle d'analyse.

## Décision

Ne pas ajouter une extraction générique fondée sur le premier nom ou nombre détecté : elle pourrait attribuer les statistiques d'un robot à un autre ou transformer un texte d'interface en robot.

Étapes nécessaires avant implémentation fiable :
1. définir un catalogue de noms/alias de robots réellement attestés ;
2. définir les libellés de champs et compétences par langue ;
3. extraire des blocs/voisinages cohérents, pas des valeurs isolées ;
4. conserver une incertitude par champ et rejeter les associations ambiguës ;
5. ajouter des fixtures de captures réelles annotées avant de raccorder l'extraction à `ScreenshotAnalysis.robots`.

## Validation

Audit statique uniquement. Aucun test, lint, build, workflow Actions, APK ou déploiement Supabase exécuté. Aucune donnée joueur modifiée. `main` intacte.
