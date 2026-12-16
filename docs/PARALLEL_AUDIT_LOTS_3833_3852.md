# Correctif — lots 3833–3852

Branche : `android/rebuild-from-main`

## Périmètre
Coach IA — fiabilité de la suite de tests du moteur de progression et validation des liens sources.

## Défauts constatés
1. Le test `largeDependencyCycleIsDetectedWithoutRecursiveTraversal` portait deux annotations `@Test` consécutives. Cette déclaration redondante peut faire échouer la compilation des tests JUnit/Kotlin.
2. Le test `progressionSourceLinksRejectUnsafeOrMalformedSchemes` n'avait aucune annotation `@Test` : ses assertions de sécurité n'étaient donc pas découvertes/exécutées par JUnit.

## Corrections
- Suppression de l'annotation `@Test` en double.
- Ajout de l'annotation `@Test` manquante au test de validation des schémas et URL.
- Aucun changement au moteur de calcul ni à ses règles de confiance, stocks, prérequis ou coûts.

## Couverture concernée
- Détection itérative des cycles de dépendances sur 12 000 étapes.
- Acceptation des liens HTTP(S) absolus avec hôte.
- Rejet des schémas dangereux (`javascript:`, `file:`), des hôtes absents, des identifiants intégrés et des URL mal formées.

## Fichier modifié
- `android/app/src/test/java/com/landsofjail/assistant/model/ProgressionCoachTest.kt`

## Validation différée et sécurité
- Correctif et rapport enregistrés sur la branche de travail.
- Tests écrits/corrigés mais non exécutés conformément à la consigne de différer la validation globale.
- Aucun test, compilation, lint, build, APK ou workflow GitHub Actions lancé.
- Aucune donnée utilisateur, profil, capture, archive, compte, session, jeton ou donnée Supabase modifié ou supprimé.
- `main` n'a pas été modifiée.
