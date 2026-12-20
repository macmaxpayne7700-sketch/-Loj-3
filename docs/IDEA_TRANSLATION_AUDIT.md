# Audit de fiabilité de la traduction des idées — lots 2953–2972

Branche : `android/rebuild-from-main`

## Isolation des propositions

`TranslatedIdeaText` conserve le résultat de traduction dans un `produceState` indexé par le texte source, la langue source et la langue cible. Lorsqu'une proposition ou une langue change, Compose relance la coroutine, mais la valeur précédente du `produceState` peut rester disponible jusqu'à l'exécution de cette coroutine.

L'interface vérifie désormais que le résultat mémorisé correspond exactement au triplet courant (texte, langue source, langue cible). Tant que ce n'est pas le cas, elle affiche le texte original et masque également l'éventuel message d'échec associé à l'ancienne traduction. Une ancienne traduction ne peut donc plus apparaître brièvement sous une nouvelle proposition ou une nouvelle combinaison de langues.

Le test unitaire couvre l'identité exacte, le changement de proposition et les changements de langue source ou cible.

## Validation

Tests ajoutés, non exécutés. Aucun build, compilation, lint, workflow GitHub Actions ou APK lancé. Aucune donnée utilisateur, profil, capture, compte, session ou donnée Supabase modifiée. `main` inchangée.
