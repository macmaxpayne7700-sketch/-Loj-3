# Correctif parallèle — lots 4053–4072

## Objectif
Supprimer l'envoi Cloud direct depuis l'effet Compose du profil actif et confier la synchronisation automatique à un worker WorkManager persistant, sans introduire deux auteurs automatiques concurrents.

## Correctifs

### 1. Autosauvegarde du profil actif
Fichier : `android/app/src/main/java/com/landsofjail/assistant/ui/LandsOfJailApp.kt`

- Le profil est toujours enregistré localement sous `BackupStorageCoordinator.withExclusive` avant toute demande Cloud.
- Le statut compte/profil passe durablement à `QUEUED`.
- Après le debounce existant de 900 ms et une nouvelle vérification de session/état de sauvegarde, l'effet Compose appelle désormais `CloudProfileAutoSyncWorker.enqueue(context, expectedUserId)`.
- Le code Compose n'appelle plus directement `syncGameAccountProfile`, ne charge plus la progression Coach pour un envoi réseau et ne peut plus déclarer lui-même `SYNCING` ou `SYNCED`.
- Si la planification échoue, le statut reste QUEUED avec un message explicite. La sauvegarde locale n'est pas déclarée corrompue.

À la recréation de l'écran/application, l'effet d'autosauvegarde est réévalué à partir des profils locaux relus depuis les préférences persistantes et peut replanifier le worker. La connexion réussie planifie également déjà le worker au niveau du dépôt d'authentification.

### 2. Worker unique pour tous les profils détenus
Fichier : `android/app/src/main/java/com/landsofjail/assistant/data/CloudProfileAutoSyncWorker.kt`

- Le filtre qui excluait le profil actif a été supprimé.
- Le worker traite maintenant tous les profils dont le registre confirme la propriété par le compte attendu, actifs et secondaires.
- Les contrôles existants restent en place : compte épinglé, validation des identifiants, payload, progression Coach, limite 750 Ko, CAS distant, statut durable et politique de retry.
- WorkManager conserve la politique `APPEND_OR_REPLACE` afin qu'une nouvelle demande arrivée pendant une synchronisation puisse déclencher un passage suivant.

### 3. Récupération des marqueurs abandonnés
Fichier : `android/app/src/main/java/com/landsofjail/assistant/ui/CloudPlayerProfileBackupCard.kt`

- La récupération après 15 minutes d'un statut `SYNCING` abandonné ne se limite plus aux profils secondaires.
- Le statut du profil actif peut lui aussi revenir à `QUEUED` et relancer le worker.

### 4. Tests de non-régression écrits
Fichier : `android/app/src/test/java/com/landsofjail/assistant/data/CloudProfileAutoSyncWorkerWiringTest.kt`

- Vérifie que l'autosauvegarde active enregistre d'abord le profil, écrit QUEUED puis planifie le worker.
- Vérifie l'absence d'envoi Cloud direct dans `LandsOfJailApp`.
- Vérifie que le worker ne filtre plus le profil actif et conserve la vérification de propriété.
- Vérifie que la récupération des statuts abandonnés couvre profils actifs et secondaires.
- Adapte le test de classification des conflits au fait que le worker est maintenant l'unique expéditeur automatique.

## Choix d'architecture et limite connue
Le worker relit le dernier profil durable dans `player_profiles_v1` sous le verrou commun, au lieu de consommer `CloudProfilePendingSnapshotStore`. Le handoff de ce flux repose donc sur les préférences locales durables + le travail WorkManager persistant. Le magasin de snapshots en attente demeure non raccordé et devra être traité séparément si l'objectif devient de centraliser également tous les autres chemins de sauvegarde dans cette outbox.

L'envoi groupé explicitement déclenché par l'utilisateur dans la carte de sauvegarde Cloud reste une action manuelle distincte; il n'est pas l'autosauvegarde Compose.

## Vérifications différées
Les fichiers modifiés ont été relus après publication. Aucun test n'a été exécuté, conformément à la consigne de différer la campagne globale. Aucun lint, build, compilation, APK ou workflow GitHub Actions lancé. Aucune donnée utilisateur ni configuration Supabase modifiée.
