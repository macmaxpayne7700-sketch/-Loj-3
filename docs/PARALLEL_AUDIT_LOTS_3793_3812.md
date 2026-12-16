# Correctif — lots 3793–3812

Branche : `android/rebuild-from-main`

## Périmètre
Coach IA — ordonnancement des prérequis du plan de progression après le passage au parcours de cycles itératif.

## Défaut corrigé
La détection des cycles était devenue itérative, mais le tri topologique préalable rescannait la totalité des étapes à chaque couche de dépendance. Un plan acyclique en longue chaîne pouvait donc déclencher un coût quadratique et ralentir fortement l'ouverture/calcul d'un plan volumineux.

## Modification
- Remplacement des rescans répétés par un ordonnancement de Kahn avec compteurs de prérequis restants et liste inverse des dépendants.
- Traitement par couches pour préserver l'ordre stable des étapes indépendantes.
- Les prérequis absents restent non satisfaits ; les étapes concernées et leurs dépendants restent non résolus et bloqués.
- Les prérequis dupliqués restent comptabilisés correctement.
- Complexité du parcours topologique ramenée à O(V + E), hors tri des éléments prêts à chaque couche.

## Test ajouté
`largeAcyclicDependencyChainIsOrderedWithoutRepeatedWholePlanScans` construit 12 000 étapes en chaîne, fournies dans l'ordre inverse, puis vérifie l'ordre topologique, l'absence de cycles/blocages et la durée totale connue. Test écrit mais non exécuté.

## Fichiers modifiés
- `android/app/src/main/java/com/landsofjail/assistant/model/ProgressionCoach.kt`
- `android/app/src/test/java/com/landsofjail/assistant/model/ProgressionCoachTest.kt`

## Validation différée et sécurité
- Aucun test, compilation, lint, build, APK ou workflow Actions lancé.
- Aucune donnée utilisateur, profil, capture, archive, compte, session, jeton ou donnée Supabase modifié ou supprimé.
- `main` et les branches historiques restent intactes.
