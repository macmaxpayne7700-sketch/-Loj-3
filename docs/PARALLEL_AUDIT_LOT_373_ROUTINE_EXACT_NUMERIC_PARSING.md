# Lot 373 — Parsing numérique exact des routines

## Défaut corrigé

Le décodage local des routines utilisait une comparaison via `Double` :

- `value.toDouble() == value.toLong().toDouble()`
- puis `value.toLong()`

Cette méthode pouvait accepter une valeur hors plage de `Long` après saturation de `toLong()`, car la conversion en `Double` de `Long.MAX_VALUE` arrondit vers la même représentation que certaines valeurs supérieures. Elle pouvait également rendre le contrôle de l'intégralité dépendant d'une conversion flottante.

## Correction

Le décodeur de `LandsOfJailApp.kt` utilise désormais `parseRoutineExactLong`, qui convertit via `BigDecimal(...).longValueExact()` :

- durées : entier exact compris entre 1 et 10 080 minutes ;
- échéances et temps en pause : entier exact positif ou nul ;
- fractions, dépassements de capacité et nombres non représentables exactement : rejetés.

La valeur de durée utilisée pour l'affichage par défaut provient maintenant du résultat validé, et non d'une seconde conversion du nombre brut.

## Régression couverte

`RoutineStateRecoveryTest.invalidRoutineFieldsAreQuarantinedInsteadOfSilentlyCoerced` couvre désormais explicitement :
- un horodatage fractionnaire (`12.5`) ;
- un horodatage exponentiel supérieur à `Long.MAX_VALUE` ;
- une durée exponentielle hors plage.

Le comportement attendu reste le même : la donnée invalide est mise en quarantaine sans écraser la valeur d'origine et les routines par défaut restent utilisables.

## État de validation

- Code modifié et commits créés sur `android/rebuild-from-main`.
- Tests de régression ajoutés, mais **non exécutés**.
- Aucun build Android, lint, GitHub Actions ou APK lancé.
- Aucune modification de `main` ni de Supabase.
