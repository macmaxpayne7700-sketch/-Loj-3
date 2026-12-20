# Lots 360 à 364 — objectifs principaux du Coach

Branche : `android/rebuild-from-main`

Périmètre : audit statique des opérations d'ajout, de modification et de suppression des objectifs de progression.

## Lot 360 — ambiguïté des anciens profils

- Le profil refuse désormais de choisir automatiquement un objectif quand plusieurs objectifs sont marqués principaux.
- La propriété `primaryObjective` renvoie `null` dans ce cas ; le Coach ne doit pas deviner.

## Lot 361 — anomalie de modification identifiée

- `upsertProgressionObjective` normalisait les anciens profils à plusieurs indicateurs principaux.
- Mais lors de la modification du deuxième objectif principal, l'ancien premier indicateur pouvait reprendre la priorité à cause de l'ordre de la liste.
- Le comportement contredisait l'intention de préserver l'identité de l'objectif principal modifié.

## Lot 362 — correction appliquée

- Si l'objectif remplacé était marqué principal, son identifiant reste le principal après modification.
- Sinon, le principal déjà présent est conservé ; en l'absence de principal, le premier objectif devient principal.
- Les autres objectifs sont conservés et les indicateurs multiples sont normalisés à un seul.
- Commit : `89f8ce32292aff04b0b312d30bac867310f113ee`.

## Lot 363 — test de régression

- Ajout d'un cas où deux objectifs historiques sont tous deux marqués principaux et où le second est modifié.
- Le test vérifie que le second reste principal et que son niveau cible est actualisé.
- Commit : `6de80da2013a717ef64fcfdb07473d9a3e4d6958`.
- Test écrit mais non exécuté.

## Lot 364 — comportement à préserver

- Un profil ambigu reste non sélectionnable tant qu'une opération explicite ne l'a pas normalisé.
- La modification d'un objectif secondaire ne lui donne pas la priorité.
- La suppression conserve un principal existant ; si le principal est supprimé, le premier restant devient principal.
- Les objectifs non concernés ne sont pas supprimés.

## État de validation

- Audit statique : effectué.
- Correction et test : commits ci-dessus.
- Tests, lint et build : non exécutés.
- APK/Actions : non lancés.
- `main` et Supabase : non modifiés.
