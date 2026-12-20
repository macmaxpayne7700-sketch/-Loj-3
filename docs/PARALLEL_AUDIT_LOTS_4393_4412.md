# Groupe 4393–4412 — coordination entre restauration ZIP et synchronisation cloud

## Périmètre
Audit du verrou de stockage, du chemin d'import ZIP, de la préparation des snapshots du worker cloud et de la conservation des révisions acquittées.

## Résultat
Aucun correctif applicatif n'a été publié dans ce groupe : le défaut observé implique une course entre une restauration locale et une requête réseau déjà préparée. Un contrôle ponctuel supplémentaire ne fermerait pas cette fenêtre de concurrence.

## Défaut confirmé
`CloudProfileAutoSyncWorker.doWork` construit son snapshot à l'intérieur de `BackupStorageCoordinator.withExclusive`, puis sort de cette section avant de parcourir les profils et d'appeler `syncGameAccountProfile`. L'import ZIP (`PlayerProfileBackupArchive.importFromUri` et `importFromFile`) utilise le même verrou et invalide les générations d'autosauvegarde, mais cette invalidation ne retire pas un snapshot déjà détenu par le worker.

Scénario :
1. Le worker lit et prépare un état local ancien, ainsi que la dernière révision cloud acquittée.
2. Le worker libère le verrou de stockage.
3. L'utilisateur restaure une archive plus récente ou provenant d'un autre appareil.
4. L'import remplace les données locales et invalide les générations d'autosauvegarde.
5. Le worker déjà préparé poursuit néanmoins sa requête réseau avec l'ancien état. Si la révision distante n'a pas changé, le contrôle CAS peut accepter cet envoi et l'ancien contenu remplace la version cloud.

La révision CAS empêche les écrasements concurrents distants non observés, mais ne sait pas qu'une restauration locale a invalidé le snapshot.

## Pourquoi aucun contrôle superficiel n'a été ajouté
Un contrôle de génération ou d'état juste avant `syncGameAccountProfile` laisserait encore une fenêtre entre le contrôle et l'envoi réseau. Le verrou actuel est un verrou synchrone de stockage ; il n'est pas conçu pour être conservé de façon sûre pendant toute une opération réseau suspendue. Déclarer ce contrôle suffisant serait trompeur.

## Correctif architectural requis
Le chantier suivant doit introduire un mécanisme durable de fencing/epoch de restauration, associé à une coordination de l'opération cloud :
- attribuer une génération durable à chaque snapshot cloud préparé ;
- invalider cette génération lors de toute restauration, avant que les nouvelles données deviennent visibles ;
- empêcher un worker dont le jeton est périmé de commencer ou de finaliser une écriture ;
- traiter explicitement les requêtes déjà parties au réseau, car l'invalidation locale seule ne peut pas annuler une requête distante en vol ;
- conserver la règle de révision distante acquittée et ne jamais adopter automatiquement une révision inconnue ;
- ajouter un test déterministe qui bloque le worker après préparation du snapshot, exécute une restauration, puis vérifie que l'ancien snapshot ne peut pas être publié.

Le mécanisme final devra fermer aussi la fenêtre entre la validation du jeton et le commit distant. Une simple vérification côté client ne peut pas garantir cela si une requête est déjà en vol ; il faudra une primitive de fencing vérifiée au point d'écriture distant, ou une stratégie équivalente qui sérialise réellement restauration et commit cloud.

## Vérifications
- Sources examinées : `BackupStorageCoordinator.kt`, `PlayerProfileBackupArchive.kt`, `CloudProfileAutoSyncWorker.kt`, `CloudProfileSyncStatusStore.kt`, et tests de sauvegarde/worker.
- Aucune donnée Supabase modifiée.
- Aucun test, lint, compilation, build, APK ou workflow Actions lancé, conformément à la consigne de différer la campagne globale.

## Conclusion
Groupe d'audit terminé. Le défaut est documenté et le correctif est reporté plutôt que de publier une protection incomplète.