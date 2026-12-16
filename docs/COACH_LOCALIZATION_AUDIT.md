# Audit de fiabilité du Coach — lots 2833–2852

Branche : `android/rebuild-from-main`

## Correction

Les identifiants de ressources personnalisées passent par une normalisation Unicode avant d'être utilisés comme clés d'inventaire. Un libellé composé uniquement de ponctuation (par exemple `!!!`) pouvait être réduit à une chaîne vide ; la fusion des stocks tentait ensuite de construire un `PlayerResourceStock` avec cet identifiant vide, ce qui pouvait interrompre le traitement.

Le repli conserve désormais le libellé brut normalisé en minuscules lorsqu'un identifiant non vide ne contient aucun caractère alphanumérique. Les libellés réellement vides restent vides et continuent d'être refusés par les contrôles existants. Aucun stock n'est supprimé ni converti en quantité confirmée supplémentaire.

## Test ajouté

Un test vérifie qu'un libellé `!!!` reste non vide et que la fusion conserve sa quantité et son statut confirmé. Test écrit, non exécuté.

## Validation

Aucun test, build, compilation, lint, GitHub Actions ou APK lancé. Aucune donnée joueur, capture, compte, session ou donnée Supabase modifiée. `main` inchangée.
