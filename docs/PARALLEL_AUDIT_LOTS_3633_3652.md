# Audit parallèle — lots 3633–3652

## Périmètre
Catalogue de progression et coûts d'entraînement des troupes :
- `ProgressionCatalog`
- `TroopTrainingCatalog`
- tests de catalogues et calculateurs associés.

## Contrôles effectués
- Cohérence des paliers de troupes I à XI pour les trois catégories.
- Verrouillage explicite des unités XI par saison et recherche Forticlad.
- Coûts unitaires et durées de base distingués des bonus de vitesse et des soins.
- Saturation des multiplications quantité × coût et quantité × durée afin d'éviter les débordements positifs.
- Refus des quantités négatives et des lignes de catalogue mal formées.
- Provenance communautaire, URL source et date de vérification des coûts.
- Exclusion volontaire des niveaux de bâtiments dont les valeurs sources sont arrondies, plutôt que d'inventer des coûts exacts.
- Prérequis des bâtiments présentés comme notes lorsqu'ils ne sont pas modélisés comme étapes calculables.

## Résultat
Aucun défaut fonctionnel supplémentaire suffisamment confirmé dans les éléments examinés. Les calculateurs protègent déjà les quantités négatives et les multiplications hors plage ; les catalogues distinguent les données exactes des références communautaires et des niveaux incomplets.

Aucune modification de code effectuée dans ce groupe.

## Limites restantes
Les valeurs communautaires doivent être confrontées au client de jeu actuel avant d'être présentées comme vérifiées en jeu. Les parcours réels du Coach et les ratios Cage/Tumulte restent à valider avec des profils représentatifs et les règles de combat actuelles.

## Validation différée
Aucun test, compilation, lint, build, APK ou workflow Actions lancé. Aucune donnée utilisateur, profil, compte, capture ou donnée Supabase modifiée ou supprimée. `main` et les branches historiques restent intactes.
