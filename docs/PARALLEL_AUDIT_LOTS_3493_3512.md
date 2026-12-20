# Audit parallèle — lots 3493–3512

## Périmètre
Durcissement du recalage des coordonnées OCR du badge de puissance vers l'image source. Branche : `android/rebuild-from-main`.

## Défaut confirmé
`mapPowerBadgeBoxesToOriginal()` divisait les coordonnées OCR par `crop.scaleFactor` sans valider ce facteur. Le type `PowerBadgeOcrCrop` étant public et constructible, une valeur nulle, négative, NaN ou infinie pouvait provoquer une exception arithmétique ou produire des coordonnées non fiables. À la différence de `mapBoxesToOriginal()`, cette voie ne disposait pas de garde-fou.

## Correction
La fonction exige maintenant un facteur strictement positif et fini avant de mapper les boîtes. Les coordonnées ne sont pas transformées si la géométrie du crop est invalide. Le chemin nominal conserve le calcul existant avec l'origine du crop.

## Tests ajoutés
- `powerBadgeBoxMappingRejectsNonPositiveOrNonFiniteScaleFactors` : rejette 0, -1, NaN et +Infinity.
- `powerBadgeBoxMappingUsesValidatedCropScaleAndOrigin` : vérifie un mapping nominal avec facteur 3 et origine (100, 200).

Tests écrits mais non exécutés.

## Commits
- Correctif : `275bb93fd26068a887f45a2fc7ce8d355b5560b3`
- Tests : `3563511f110852ee8e56edac46f09505e4e6702c`

## Validation différée
Aucun test, build, lint, compilation, APK ou workflow Actions lancé. Aucune capture réelle, donnée utilisateur, profil, archive, compte, session, jeton ou donnée Supabase modifié ou supprimé. `main` reste intacte.

## À reprendre
La campagne finale doit vérifier les coordonnées de crops réels sur plusieurs résolutions, les rotations éventuelles, les limites d'image et le comportement OCR sur appareils à mémoire limitée.
