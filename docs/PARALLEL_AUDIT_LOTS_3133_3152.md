# Groupe 3133–3152 — identité stricte des lots de synchronisation cloud

Date : 16/12/2026  
Branche : `android/rebuild-from-main`  
Registre maître : [Issue #5](https://github.com/macmaxpayne7700-sketch/-Loj-3/issues/5)

## Résultat

Le rapport `PARALLEL_AUDIT_LOTS_3113_3132.md` existait déjà sur la branche et couvre les reprises HTTP temporaires. Pour éviter de réutiliser des numéros de lots, le correctif additionnel ci-dessous est enregistré sous 3133–3152.

Correction d'une incohérence dans `CloudProfileBatchIdentity`.

Avant correction, la classe acceptait des valeurs arbitraires telles que `user-a`, tant qu'elles n'étaient pas vides, entourées d'espaces ou composées de caractères de contrôle. Or le reste du mécanisme d'authentification Supabase valide les identifiants de compte comme des UUID. Le garde-fou de lot multi-profils n'appliquait donc pas la même règle.

## Correction

- Le constructeur exige maintenant `isValidSupabaseUserId(userId)`.
- `requireSameAccount()` vérifie également que l'identité active est un UUID Supabase valide.
- La comparaison reste exacte : aucune normalisation, conversion ou adoption d'un autre compte.
- Un changement de compte, une identité mal formée ou une valeur non UUID interrompent le lot avant l'envoi du profil suivant.

## Tests ajoutés / adaptés

`CloudProfileBatchIdentityTest.kt` couvre :
- même UUID après renouvellement du jeton ;
- changement de compte ;
- identifiant absent ou composé d'espaces ;
- espaces périphériques et caractères de contrôle ;
- UUID incomplet ;
- caractère non hexadécimal.

**Tests écrits mais non exécutés**, conformément à la règle de différer la validation globale.

## Fichiers

- `android/app/src/main/java/com/landsofjail/assistant/data/CloudProfileBatchIdentity.kt`
- `android/app/src/test/java/com/landsofjail/assistant/data/CloudProfileBatchIdentityTest.kt`
- `docs/CLOUD_BACKUP_AUDIT.md`

## Commits

- Code : `681ee2cff2487c7bf3ec8249f79c6266d46af597`
- Test : `1054f4a0b88af05d85bac9f6c1606d6a9fa608ee`
- Audit : `2ff05196d1802524e7618a2d09ce6f596b406bc9`
- Correction de numérotation : `0ba39d59fbaf3aadc56cc04abd4b71c246e5447f`

## Limites et protection des données

Aucun test, compilation, lint, build, workflow GitHub Actions ou APK lancé. Aucun profil, capture, compte, session, jeton ou contenu Supabase modifié ou supprimé. Aucun appel réseau ou changement de schéma/politique Supabase. `main` et les branches historiques restent intactes.
