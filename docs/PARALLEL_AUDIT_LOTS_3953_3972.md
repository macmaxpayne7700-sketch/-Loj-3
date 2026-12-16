# Audit parallèle — lots 3953–3972

## Périmètre
Compatibilité des anciennes versions de profils, migration des préférences historiques, reprise après mise à jour et non-réapparition des données supprimées volontairement.

## Fichiers audités
- `LegacyProfileMigration.kt`
- `ProgressionProfileMigration.kt`
- `GameModels.kt` (modèles sérialisés des profils)
- `LegacyProfileMigrationTest.kt`
- Initialisation et chargement des profils dans `LandsOfJailApp.kt`.

## Défaut confirmé et corrigé
La migration des anciennes préférences plates (`lands_of_jail_account_v1`) était documentée comme une opération ponctuelle, mais elle ne possédait pas de marqueur de fin dédié. Les anciennes sources sont volontairement conservées, et la migration était donc réévaluée à chaque démarrage.

Si un utilisateur supprimait ensuite un champ migré (par exemple, tous ses héros), une exécution ultérieure pouvait réimporter les anciennes valeurs et annuler sa modification.

### Correction
- Ajout du marqueur strict `legacy_profile_migration_complete_v1`.
- Un marqueur présent avec un type inattendu bloque la fusion au lieu d'être interprété comme faux.
- Après une migration contenant des données, le profil résultant et le marqueur de fin sont enregistrés dans le même commit SharedPreferences.
- Si l'écriture atomique échoue, l'application conserve les sources historiques et ne valide pas le marqueur.
- Une migration déjà terminée retourne les profils courants sans réimporter les sources. Les données historiques ne sont pas supprimées.

## Compatibilité et autres vérifications
- Les modèles de profil conservent des valeurs par défaut pour les champs ajoutés historiquement; le JSON applicatif ignore les clés inconnues pour permettre la lecture de profils provenant d'une version plus récente.
- Les données historiques mal formées sont mises en quarantaine et empêchent une fusion silencieuse lorsqu'elles peuvent contenir des données utilisateur.
- La migration Coach vérifie strictement les identifiants, les types de marqueurs, les stocks et les codecs. Les anciens DataStore et SharedPreferences sont conservés; le checkpoint cible n'est écrit qu'après validation.
- Les migrations d'objectifs/SvS et de lien cloud ont leurs propres marqueurs et commits, distincts du pont des anciennes préférences de profil.
- La barrière de restauration ZIP continue d'empêcher la fusion des anciennes données locales dans un profil restauré.

## Test ajouté
`completedLegacyProfileMigrationDoesNotResurrectUserClearedFields` vérifie :
1. migration des anciennes données et persistance du profil avec le marqueur;
2. suppression volontaire des héros après migration;
3. absence de réimportation au second passage;
4. conservation des préférences historiques sources.

## Validation différée
Test ajouté mais non exécuté. Aucun test, lint, build, APK ou workflow GitHub Actions n'a été lancé. La campagne complète sera déclenchée uniquement après la fin et la vérification de tous les chantiers.
