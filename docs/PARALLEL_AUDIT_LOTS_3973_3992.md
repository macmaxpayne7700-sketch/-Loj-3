# Audit parallèle — lots 3973–3992

## Périmètre
Intégrité du registre local des profils au démarrage et après restauration ZIP, compatibilité des profils persistés et cohérence avec les identifiants utilisés par le registre de propriété.

## Défaut confirmé
Le chargement initial de `player_profiles_v1` vérifiait que l'identifiant actif correspondait à au moins un profil, mais ne validait pas l'unicité de tous les identifiants. Le rechargement après restauration ZIP ne vérifiait pas non plus cette unicité.

Deux entrées portant le même identifiant peuvent partager les mêmes clés de données par profil (Coach, propriété, stocks et synchronisation). Les traitements basés sur `filterNot { it.id == ... }` peuvent alors remplacer plusieurs entrées à la fois ou sélectionner une entrée ambiguë.

## Correctif
Ajout de `LegacyProfileMigration.validateProfileCollection` :
- refuse les registres de plus de 100 profils (limite cohérente avec l'archive et le registre de propriété);
- impose les identifiants de profil de 8 à 80 caractères alphanumériques, tirets ou underscores, cohérents avec `ProfileOwnershipRegistry`;
- refuse les identifiants dupliqués;
- n'essaie jamais de dédupliquer ou fusionner automatiquement des profils, afin de ne pas perdre de données.

La validation est appelée :
- avant la migration historique au premier chargement;
- après la migration;
- au rechargement des profils après restauration ZIP.

En cas d'incohérence, le chargement échoue de manière visible plutôt que d'associer des données de profils différents.

## Tests ajoutés
- `persistedProfileCollectionRejectsDuplicateAndInvalidIdentities`
- `persistedProfileCollectionRejectsMoreThanOneHundredProfiles`

Tests écrits mais non exécutés.

## Autres contrôles
- `SavedPlayerProfile` utilise des valeurs par défaut pour les champs ajoutés progressivement, et le chargeur JSON applicatif ignore les clés inconnues.
- `ProfileOwnershipStore` échoue en mode fermé si le registre est corrompu, si les types sont incorrects ou si un marqueur de compte est invalide.
- La restauration cloud écrit les données du profil et le marqueur de propriété dans le même commit de préférences.
- Le manifeste Android conserve `allowBackup=false`, évitant une restauration automatique opaque des préférences en dehors du flux de sauvegarde ZIP contrôlé.

## Validation différée
Aucun test, lint, build, APK ou workflow GitHub Actions n'a été lancé. La campagne complète reste réservée à la fin de tous les chantiers, conformément à la consigne du projet.
