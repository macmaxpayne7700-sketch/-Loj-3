# Audit parallèle — lots 3593–3612

## Périmètre
Historique des observations du résolveur de données des calculateurs : `CalculatorObservationHistory.upsert`.

## Défaut confirmé
La méthode recherchait seulement le premier doublon exact d'une observation (même clé, valeur, provenance, horodatage et indicateur de remplacement manuel). Si une ancienne liste contenait déjà plusieurs occurrences identiques, un nouvel upsert mettait à jour la confiance du premier élément, mais laissait les autres doublons dans l'historique. La fonction ne rétablissait donc pas complètement l'idempotence en présence de données historiques déjà dupliquées.

## Correction
- Recherche de toutes les occurrences ayant la même identité fonctionnelle.
- Conservation d'une seule entrée.
- Conservation de la meilleure confiance connue parmi les doublons existants et la nouvelle observation.
- Conservation des observations distinctes, notamment celles issues d'une autre provenance ou d'un autre champ.
- Aucun effacement global ni modification des données persistées directement : le changement agit uniquement sur la liste retournée par l'upsert.

## Test ajouté
`upsertCollapsesLegacyExactDuplicatesAndKeepsBestConfidence` vérifie la réduction de doublons et la conservation de la confiance maximale ainsi que d'une observation indépendante. Test écrit mais non exécuté.

## Commits
- Correctif : `22ee3b525930f7d7c417a103898761398b2edb64`
- Test : `02efbc3767c66a589ac9317f309722153c567cb5`

## Validation différée
Aucun test, compilation, lint, build, APK ou workflow Actions lancé. Aucune donnée utilisateur, profil, compte, capture ou donnée Supabase modifiée ou supprimée. `main` et les branches historiques restent intactes.

## À reprendre
Valider lors de la campagne finale la migration des historiques existants et les parcours réels des calculateurs avec des observations de provenance mixte.
