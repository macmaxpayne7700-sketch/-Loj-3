# Audit parallèle — lots 3993–4012

## Périmètre
Audit ciblé des préférences Android, des marqueurs de migration, de la propriété des profils et des écritures concurrentes pendant export/import ZIP et synchronisation.

## Fichiers examinés
- `SettingsScreen.kt`
- `LegacyProfileMigration.kt`
- `ProfileOwnershipStore.kt`
- `ProfileOwnershipRegistry.kt`
- `BackupStorageCoordinator.kt`
- `ProgressionProfileMigration.kt`
- `PlayerProfileBackupArchive.kt`
- `ProfileOwnershipStoreTest.kt`
- `BackupStorageCoordinatorTest.kt`

## Résultats
Aucun défaut nouveau suffisamment démontré pour justifier une modification du code dans ce groupe.

Contrôles positifs :
- Les marqueurs de migration sont traités comme données de contrôle typées strictement; une valeur de type inattendu bloque la fusion.
- La migration historique écrit le profil converti et son marqueur de fin dans le même commit SharedPreferences; les sources historiques restent présentes.
- Les marqueurs de propriété sont validés en lecture et en écriture; une corruption bloque la synchronisation plutôt que d'attribuer un propriétaire par défaut.
- La restauration du profil et de son marqueur de propriété peut être préparée dans le même éditeur SharedPreferences, puis publiée par un seul commit.
- Le coordinateur sérialise les opérations exclusives et l'invalidation des générations d'autosauvegarde; les tests existants couvrent les interblocages d'ordre et les courses principales.
- L'export/import ZIP valide les identités de profils, l'identifiant actif, les types de préférences incluses et les limites de taille avant de publier les données.

## Décision
Pas de patch artificiel ni de nouveau test redondant. Les tests existants restent à exécuter dans la campagne finale, conformément à la consigne de différer tests, lint, compilation, APK et workflows Actions jusqu'à la fin de tous les audits.

## Préservation
Aucune donnée utilisateur, préférence, migration ou propriété cloud n'a été modifiée. Branche de travail uniquement; `main` reste inchangée.
