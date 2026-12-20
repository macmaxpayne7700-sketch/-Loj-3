# Audit parallèle — lots 3573–3592

## Périmètre
Invariant de sécurité arithmétique des allocations de troupes du Coach, dans `RallyTroopRatio.kt`.

## Défaut confirmé
`RallyTroopAllocation` est une data class publique. Son constructeur vérifiait que chaque catégorie de troupes était non négative, mais ne garantissait pas que leur somme tenait dans un `Long`. La méthode `total()` pouvait donc déborder et retourner une valeur négative ou incorrecte si une allocation était construite directement avec des valeurs extrêmes. Le calculateur de ratios appliquait déjà des valeurs cohérentes, mais le type exposait un invariant incomplet à ses autres appelants.

## Correction
- Le constructeur vérifie maintenant `shield + bomber` avant addition.
- Il vérifie ensuite que l'ajout de `shooter` reste dans la plage `Long`.
- Les allocations valides produites par le calculateur restent inchangées.
- Aucun ratio de jeu ni conseil tactique n'a été modifié.

## Tests ajoutés
- `allocationConstructorRejectsOverflowingTroopTotal`
- `allocationConstructorRejectsOverflowInFinalAddition`

Tests écrits mais non exécutés.

## Commits
- Correctif : `b623a28f6ffb12bd2d5e8c7cf340d0d9e2532b26`
- Tests : `eb5d79da99e3d3d1ed020c57a67e6acd2559d9f8`

## Validation différée
Aucun test, compilation, lint, build, APK ou workflow Actions lancé. Aucune donnée utilisateur, profil, compte, capture ou donnée Supabase modifiée ou supprimée. `main` et les branches historiques restent intactes.

## À reprendre
Exécuter les tests du calculateur de ratios et valider les valeurs limites lors de la campagne finale Coach/Cage/Tumulte.
