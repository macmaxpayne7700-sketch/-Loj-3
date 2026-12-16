# Audit de fiabilité du Coach — lots 2833–2872

Branche : `android/rebuild-from-main`

## Lots 2833–2852 — stocks de ressources

Les identifiants de ressources personnalisées passent par une normalisation Unicode avant d'être utilisés comme clés d'inventaire. Un libellé composé uniquement de ponctuation (par exemple `!!!`) pouvait être réduit à une chaîne vide ; la fusion des stocks tentait ensuite de construire un `PlayerResourceStock` avec cet identifiant vide, ce qui pouvait interrompre le traitement.

Le repli conserve désormais le libellé brut normalisé en minuscules lorsqu'un identifiant non vide ne contient aucun caractère alphanumérique. Les libellés réellement vides restent vides et continuent d'être refusés par les contrôles existants. Test ajouté, non exécuté.

## Lots 2853–2872 — observations de bâtiments

Le même défaut existait dans `canonicalProgressionBuildingId` : une observation OCR de bâtiment portant un libellé non vide composé uniquement de ponctuation était normalisée en identifiant vide. `mergeProgressionLevelObservations` reconstruisait alors un `ProgressionLevelRecord` avec cet identifiant vide, en contradiction avec la validation du modèle.

Le repli conserve maintenant le libellé personnalisé non vide en minuscules ; une entrée réellement vide reste vide. Le test ajouté couvre le libellé `!!!`, la conservation du niveau et de l'horodatage, le fait que l'observation OCR reste non confirmée, et le comportement d'un identifiant composé d'espaces.

## Validation

Test de non-régression écrit, non exécuté. Aucun build, compilation, lint, GitHub Actions ou APK lancé. Aucune donnée joueur, capture, compte, session ou donnée Supabase modifiée. `main` inchangée.
