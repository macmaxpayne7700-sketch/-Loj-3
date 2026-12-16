# Groupe 2953–2972 — isolation de la traduction des idées

Branche de travail : `android/rebuild-from-main`

## Problème corrigé

Dans `TranslatedIdeaText`, `produceState` est relancé lorsque le texte d'une idée ou la paire de langues change. Sa valeur précédente peut toutefois rester exposée jusqu'au démarrage de la nouvelle coroutine. Pendant cette courte fenêtre, l'interface pouvait afficher la traduction de la proposition précédente dans la carte de la nouvelle proposition.

## Changements réalisés

- `IdeaTranslationState` mémorise désormais le texte source et les deux codes de langue associés au résultat.
- Ajout de `isIdeaTranslationStateCurrent` pour comparer le résultat avec la proposition et la paire de langues actuellement affichées.
- Tant que le résultat n'est pas associé à l'entrée courante, l'écran montre le texte original.
- Le message « traduction indisponible » n'est affiché que pour une traduction correspondant à l'entrée courante.
- Ajout de `TranslatedIdeaTextTest.kt` : identité exacte, nouvelle proposition, changement de langue source et changement de langue cible.
- Ajout de `docs/IDEA_TRANSLATION_AUDIT.md`.

## État des vérifications

Tests écrits, non exécutés. Aucun build, compilation, lint, workflow GitHub Actions ou APK lancé, conformément à la consigne de différer la validation globale jusqu'à la fin des groupes.

Aucune donnée utilisateur, profil, capture, compte, session ou donnée Supabase modifiée.

## Lots comptabilisés

2953–2972 (groupe de suivi de 20 lots ; les changements décrits ci-dessus constituent le correctif effectivement réalisé).
