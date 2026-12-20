# Audit parallèle — lots 3913–3932

## Périmètre
Récupération cloud après reconnexion ou changement de compte, reprise après interruption, restauration et prévention des doublons.

## Fichiers audités
- `CloudProfileAutoSyncWorker.kt`
- `CloudProfilePendingSnapshotStore.kt`
- `CloudProfileSyncStatusStore.kt`
- `SupabaseAuthRepository.kt`
- `CloudProfileBatchIdentity.kt`
- Tests associés, ainsi que le flux d'autosauvegarde dans `LandsOfJailApp.kt`.

## Résultats confirmés
1. Le worker est épinglé à l'identifiant du compte attendu et s'arrête si la session active ne correspond plus.
2. Chaque profil secondaire est vérifié avant écriture distante. Le dépôt vérifie à nouveau l'identité après le renouvellement de session et avant la fin de la synchronisation.
3. Le renouvellement de jeton compare la session stockée avant de persister les nouveaux jetons. Une connexion ou déconnexion concurrente n'est donc pas remplacée par une ancienne réponse réseau.
4. Le stockage des snapshots utilise des générations persistantes, un verrou processus + verrou fichier, un écrit atomique et un journal d'accusé de réception durable. Une génération ancienne ne peut pas effacer un snapshot plus récent.
5. Le statut de synchronisation est séparé par compte et profil. La récupération d'un statut SYNCING ne s'applique qu'au compte propriétaire et qu'aux horodatages suffisamment anciens.
6. La file `CloudProfilePendingSnapshotStore` n'est pas encore raccordée au flux de synchronisation du profil actif. Le flux actif reste le seul écrivain pour ce profil; le test de câblage protège explicitement cette règle. L'activer sans refonte coordonnée introduirait un risque de double écriture. Ce raccordement reste un chantier distinct.

## Renforcement réalisé
Ajout du test `futureSyncingTimestampIsNotRequeuedWhenDeviceClockMovesBackwards` dans `CloudProfileSyncStatusStoreTest.kt`. Il vérifie qu'un statut SYNCING daté dans le futur n'est pas déclaré abandonné lorsque l'horloge de l'appareil courant est en retard.

## Limites de validation
Tests ajoutés mais non exécutés conformément à la consigne de chantier. Aucun test, lint, build, APK ou workflow GitHub Actions n'a été lancé.

## Conclusion
Aucun défaut démontré justifiant une modification du mécanisme d'authentification ou de l'outbox n'a été trouvé dans ce périmètre. Les protections existantes sont conservées; le cas de dérive d'horloge est désormais couvert par un test. Le raccordement de l'outbox au profil actif reste explicitement non réalisé.
