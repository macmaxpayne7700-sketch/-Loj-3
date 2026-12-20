# Audit parallèle — lots 3873–3892

## Périmètre
Migration des profils Coach, sauvegarde/restauration ZIP, conservation des objectifs et cohérence des données après import.

## Audit effectué
- Vérification de `ProgressionProfileMigration` : les sources historiques DataStore et SharedPreferences sont décodées strictement; un profil corrompu, vide ou associé à un autre identifiant interrompt la migration sans effacer la source.
- Vérification des marqueurs de migration : une valeur présente avec un type inattendu bloque la migration au lieu d'être assimilée à `false`.
- Vérification de l'import/export ZIP : les préférences Coach par profil et leurs marqueurs sont inclus dans le snapshot local autorisé; les marqueurs sont classés avant les clés de profil pour éviter de traiter un booléen comme du JSON Coach.
- Vérification du remplacement et du rollback : l'import remplace les clés de progression de la destination, conserve les préférences sans rapport, et restaure les valeurs précédentes en cas d'échec du commit.
- Vérification de la migration des profils DataStore et SharedPreferences : les données sources historiques sont conservées; les objectifs et niveaux passent par le codec du Coach.

## Renforcement apporté
Le test d'intégration `legacyCoachDataStoreIsMigratedAndIncludedInZipTransfer` couvre maintenant deux objectifs distincts (principal et secondaire), en plus des niveaux. Il vérifie l'égalité des objectifs et de l'objectif principal après migration, export ZIP puis import ZIP sur un état local simulant un autre appareil.

## Fichier modifié
- `android/app/src/test/java/com/landsofjail/assistant/data/PlayerProfileBackupArchiveTest.kt`

## Résultat
Aucun défaut de perte des objectifs n'a été constaté dans le chemin audité; le code de migration et de restauration existant conserve les données. Le lot ajoute une preuve de non-régression sur le trajet complet DataStore historique → migration → ZIP → restauration.

Tests écrits mais non exécutés conformément à la consigne de différer la validation globale jusqu'à la fin des lots. Aucun test, lint, build, APK ou workflow GitHub Actions lancé.
