# Correctif — lots 3773–3792

Branche : `android/rebuild-from-main`

## Périmètre
Coach IA — détection des cycles dans les prérequis du plan de progression.

## Défaut corrigé
La détection des cycles utilisait une traversée récursive (`reachesTarget`). Un plan importé ou construit avec une chaîne de dépendances cyclique très profonde pouvait épuiser la pile JVM. La méthode répétait également des recherches de chemins depuis plusieurs sommets.

## Modification
- Remplacement de la recherche récursive par l'algorithme itératif de Kosaraju.
- Construction du graphe des étapes non résolues et de son graphe inversé.
- Deux parcours en profondeur itératifs avec pile explicite et cadres d'itération.
- Les composantes fortement connexes de plusieurs sommets, ainsi que les auto-boucles, restent classées comme cycliques.
- Les étapes dépendant d'un cycle restent bloquées en aval et ne sont pas classées comme membres du cycle.
- Le comportement des prérequis manquants et l'ordre topologique des étapes résolues ne sont pas modifiés.

## Test ajouté
`largeDependencyCycleIsDetectedWithoutRecursiveTraversal` construit un cycle de 12 000 étapes et vérifie que toutes les étapes sont signalées cycliques, qu'aucune n'est classée comme simplement bloquée et que la durée totale reste inconnue.

Test ajouté mais non exécuté, conformément à la consigne de différer les validations globales.

## Fichiers modifiés
- `android/app/src/main/java/com/landsofjail/assistant/model/ProgressionCoach.kt`
- `android/app/src/test/java/com/landsofjail/assistant/model/ProgressionCoachTest.kt`

## Validation différée et sécurité
- Aucun test, compilation, lint, build, APK ou workflow Actions lancé.
- Aucune donnée utilisateur, profil, capture, archive, compte, session, jeton ou donnée Supabase modifié ou supprimé.
- `main` et les branches historiques restent intactes.
