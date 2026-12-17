# Groupe 4073–4092 — outbox cloud, sauvegarde manuelle et concurrence

## Périmètre audité

- `CloudProfilePendingSnapshotStore.kt` et ses tests.
- `CloudProfileAutoSyncWorker.kt`.
- `CloudPlayerProfileBackupCard.kt` : reprise des statuts et action manuelle « Envoyer les profils ».
- `CloudProfileSyncStatusStore.kt`.
- `BackupStorageCoordinator.kt`.
- `SupabaseAuthRepository.syncGameAccountProfile()`.
- Tests de câblage du worker et tests du magasin d'outbox.

## Constat 1 — le magasin d'outbox reste non raccordé aux deux envois examinés

Le worker reconstruit son snapshot depuis `player_profiles_v1` et les données Coach, sous `BackupStorageCoordinator.withExclusive`, puis libère ce verrou avant les requêtes réseau. L'action manuelle construit elle aussi une liste cohérente sous ce verrou, puis appelle directement `syncGameAccountProfile()` pour chaque profil après la sortie du verrou.

Aucun des deux chemins examinés n'appelle `CloudProfilePendingSnapshotStore.writeNext()`, `read()` ou `acknowledgeIfGeneration()`. Il ne faut donc pas présenter le magasin comme une file active ni comme la source durable actuellement consommée par WorkManager. Son branchement demanderait une décision d'architecture supplémentaire : producteur unique, consommation des générations et accusé distant liés à la bonne révision, reprise et suppression après ACK. Un raccordement partiel créerait deux sources de vérité.

## Constat 2 — les deux chemins d'envoi peuvent se chevaucher, mais le CAS distant empêche l'écrasement aveugle

Le bouton manuel envoie directement les profils; le worker est le chemin automatique. Les deux peuvent donc lire des snapshots locaux successifs et tenter d'écrire le même profil en parallèle. Le verrou `BackupStorageCoordinator` protège la lecture/constitution locale, pas toute la durée de l'envoi réseau.

La méthode `syncGameAccountProfile()` relit `updated_at`, puis met à jour uniquement la ligne correspondant exactement à cette révision. Lors d'une création concurrente, `resolution=ignore-duplicates` empêche le second créateur de transformer son insertion en écrasement. Si les deux circuits tentent de modifier une ligne existante à partir de la même révision, une seule mise à jour CAS peut réussir; l'autre reçoit un conflit explicite (zéro ligne retournée). Le worker classe ce conflit comme terminal et le bouton manuel signale l'interruption/les profils déjà envoyés.

Ce mécanisme protège contre une écriture concurrente silencieuse. Il ne garantit pas que les deux opérations se terminent toutes les deux sans conflit : l'utilisateur peut devoir relancer le chemin perdant après actualisation. Aucun changement de logique d'envoi n'est justifié dans ce groupe sans refonte cohérente du flux manuel vers le worker.

## Constat 3 — protection locale et reprise

- Les deux chemins prennent un snapshot des profils sous `BackupStorageCoordinator.withExclusive`; les appels réseau sont effectués hors verrou.
- Le worker vérifie le compte attendu et la propriété de chaque profil, valide le profil et la progression Coach, et limite le payload à 750 Ko.
- Le statut `SYNCING` est écrit avant l'appel réseau; un échec d'écriture du statut empêche l'envoi.
- Après un CAS distant réussi, si l'écriture locale `SYNCED` échoue, le worker ne rejoue pas aveuglément le payload ancien.
- La carte réévalue les statuts abandonnés pour profils actifs et secondaires et reprogramme le worker après vérification de la session.
- Le KDoc de `requeueStaleSyncing()` disait encore d'exclure le profil actif, contrairement au câblage depuis le groupe 4053–4072. Le commentaire a été corrigé pour refléter la responsabilité actuelle de WorkManager sur les deux catégories de profils.

## Magasin d'outbox : état des protections déjà présentes

Les sources et tests vérifiés couvrent notamment :
- isolation par compte et profil;
- compteur de génération durable et refus de réutilisation;
- verrou JVM et verrou de fichier inter-processus;
- refus de remplacer un snapshot corrompu ou surdimensionné;
- validation stricte de l'enveloppe et du JSON;
- persistance de l'ACK avant suppression du payload;
- nettoyage après interruption et refus d'ACK d'une génération différente.

Ces protections sont utiles, mais ne prouvent pas que l'outbox participe actuellement à l'envoi automatique.

## Modifications de ce groupe

- Correction documentaire du contrat de reprise dans `CloudProfileSyncStatusStore.kt`; aucune modification du comportement d'exécution.
- Aucun test nouveau : les tests d'outbox, de câblage, de reprise et de CAS existants couvrent déjà les propriétés examinées. Ils restent à exécuter lors de la campagne finale.

## Décision / suites explicites

1. Conserver le CAS comme protection de concurrence actuelle; accepter qu'un des deux circuits puisse recevoir un conflit et être relancé.
2. Garder le raccordement de `CloudProfilePendingSnapshotStore` comme chantier d'architecture distinct, à traiter uniquement avec un consommateur unique et un protocole ACK cohérent.
3. Ne pas supprimer le bouton manuel ni le transformer en simple enqueue dans ce lot : son résultat actuel fournit un bilan d'envoi par profils, et son remplacement demanderait une refonte UX et du suivi d'état.

## Vérifications différées

Aucun test, lint, compilation, build, APK ou workflow GitHub Actions n'a été lancé, conformément à la consigne de regrouper les essais après l'audit complet.
