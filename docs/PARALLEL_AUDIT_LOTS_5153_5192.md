# Groupe 5153–5192 — file durable cloud et cohérence des envois

## Périmètre
Relecture de :
- `CloudProfilePendingSnapshotStore.kt`
- `CloudProfileAutoSyncWorker.kt`
- `CloudProfileSyncStatusStore.kt`
- `BackupStorageCoordinator.kt`
- `CloudPlayerProfileBackupCard.kt`
- `LandsOfJailApp.kt`

## Constat principal : deux mécanismes distincts
Le dépôt contient un outbox durable `CloudProfilePendingSnapshotStore` avec :
- fichiers atomiques par profil + compte ;
- compteur de génération persistant ;
- registre d'accusé de réception persistant ;
- validation du contenu et des identifiants ;
- suppression du payload seulement après accusé durable.

Cependant, dans les chemins d'envoi examinés :
- `CloudProfileAutoSyncWorker` ne référence pas `CloudProfilePendingSnapshotStore`, `writeNext` ou `acknowledgeIfGeneration` ;
- le worker reconstruit la charge depuis `player_profiles_v1` et les données de progression sous `BackupStorageCoordinator.withExclusive`, puis envoie cette photographie après la libération du verrou ;
- `CloudPlayerProfileBackupCard` construit également son lot à partir des données locales et appelle directement le dépôt cloud ;
- `LandsOfJailApp` ne raccorde pas ce stockage durable aux appels visibles examinés.

Les deux mécanismes ne constituent donc pas, dans ces parcours, une seule file transactionnelle. Le statut QUEUED/SYNCING et WorkManager assurent la reprise d'un travail, mais le payload exact n'est pas celui que l'outbox durable conserve.

## Conséquences et limites
1. Après une interruption avant l'envoi, le worker peut reprendre avec l'état local le plus récent, et non nécessairement le payload exact qui avait été placé en attente. C'est cohérent avec une synchronisation « dernière version locale », mais pas avec une garantie de livraison d'un événement immuable.
2. Le stockage outbox, s'il est utilisé ailleurs ou ultérieurement, ne doit pas être présenté comme garantissant la reprise du worker tant que son écriture/lecture/ACK ne sont pas raccordés à tous les chemins d'envoi.
3. Le verrou local protège la constitution de la photographie mais est libéré avant l'appel réseau. Il ne neutralise pas une restauration ZIP intervenue ensuite : l'ancien snapshot peut toujours partir. Le fencing serveur atomique reste donc indispensable et demeure suivi dans les rapports précédents.
4. Le worker traite les profils de manière séquentielle. Un échec terminal pour un profil arrête le lot ; les profils suivants attendent une nouvelle exécution. C'est conservateur et évite de continuer avec un lot potentiellement incohérent, mais doit être pris en compte dans l'expérience utilisateur.
5. Le registre de statut conserve la dernière révision distante acquittée lors des transitions intermédiaires, ce qui empêche une reprise de repartir d'une révision distante simplement relue.

## Décision
Rapport seulement. Je n'ai pas raccordé l'outbox au worker dans ce groupe : cela modifierait la sémantique de synchronisation, les règles de coalescence des snapshots, l'ordre des générations, l'ACK après commit distant et les interactions avec les restaurations. Le faire sans traiter en même temps le fencing serveur pourrait donner une garantie trompeuse.

## Suite recommandée
Concevoir un contrat unique :
1. écrire atomiquement le snapshot immuable et sa génération ;
2. faire transporter au worker les identifiants profil/compte/génération ;
3. relire et valider exactement ce snapshot ;
4. vérifier session, propriété et fencing serveur au moment de l'écriture ;
5. persister la révision distante acquittée ;
6. acquitter la génération et supprimer le payload ;
7. conserver les conflits terminaux pour résolution explicite, sans retry aveugle.

Les envois manuels doivent utiliser le même contrat ou rester explicitement séparés avec des garanties documentées.

## Vérifications
- Sources GitHub relues sur `android/rebuild-from-main`.
- Le worker ne contient aucune référence au stockage outbox ni à ses méthodes d'écriture/ACK.
- Aucun test exécuté.
- Aucun lint, build, compilation, APK ou workflow Actions lancé.
- Aucune migration ou écriture Supabase ; aucune donnée de production modifiée.
- `main` non modifiée.
