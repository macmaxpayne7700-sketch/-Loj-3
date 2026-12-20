# Lots 2053–2072 — fondation de file persistante du profil actif

Date : 16/12/2026  
Branche : `android/rebuild-from-main`

## Livrable

Nouveau fichier :
`android/app/src/main/java/com/landsofjail/assistant/data/CloudProfilePendingSnapshotStore.kt`

Le store conserve un snapshot cloud immuable dans le répertoire privé Android `noBackupFilesDir/cloud_profile_outbox_v1`, avec un fichier atomique par profil et compte.

### Garanties apportées
- Écriture atomique avec `android.util.AtomicFile`.
- Identité du compte et du profil vérifiée à la lecture.
- Aucun jeton d'accès ou de renouvellement stocké.
- Génération strictement positive.
- Limite de 750 000 octets alignée sur le payload cloud des profils.
- Lecture fail-closed si le fichier est absent, corrompu ou ne correspond pas à l'identité attendue.
- Suppression conditionnelle par génération : un acquittement ancien ne peut pas effacer un snapshot plus récent.

### Tests ajoutés
Nouveau fichier :
`android/app/src/test/java/com/landsofjail/assistant/data/CloudProfilePendingSnapshotStoreTest.kt`

Couvre la persistance après recréation du store, l'isolation profil/compte, la protection des générations récentes et les limites de taille. Tests non exécutés.

## Limite importante
Cette étape crée le mécanisme de stockage, mais ne le branche pas encore à l'autosave Compose et ne fait pas encore consommer l'outbox par WorkManager. La reprise automatique du profil actif après fermeture forcée n'est donc **pas encore opérationnelle**. L'intégration devra préserver l'exclusion des deux écrivains et vérifier la révision distante avant toute reprise.

Aucune donnée cloud ou joueur n'a été modifiée. Aucun profil ou fichier utilisateur supprimé. Aucun test, build, lint, workflow Actions ou APK lancé.
