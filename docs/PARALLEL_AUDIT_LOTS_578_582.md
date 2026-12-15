# Lots 578 à 582 — conservation des captures partagées concurrentes

Branche : `android/rebuild-from-main`  
Base vérifiée : `c59f25b43335b2d7d205d4a88b5a8becda3fdf03`

## Lot 578 — suppression sélective de la boîte de réception

**FAIT — défaut corrigé**

L'ancien callback effaçait toute la clé `pending_uris` après qu'un lot avait été confirmé dans la file durable. Si un nouveau partage arrivait pendant le staging du premier lot, le callback pouvait effacer aussi cette nouvelle capture, avant que le second effet Compose ne la traite.

La consommation reçoit maintenant la liste exacte des URI du lot confirmé. Sous `BackupStorageCoordinator.withExclusive`, MainActivity relit la boîte de réception la plus récente, retire uniquement les URI confirmées et réécrit les autres. Le callback ne vide plus aveuglément toute la boîte.

Commit : `8ae3ea04eda7bc571ee32e02c2488b484e32df1b`.

## Lot 579 — contrat explicite entre l'interface et MainActivity

**FAIT**

Le callback passe de `() -> Unit` à `(List<Uri>) -> Unit`. L'interface ne demande la consommation qu'après avoir relu la file persistée et confirmé que toutes les sources du lot sont présentes dans celle-ci.

Commit : `0ef4f23ba92e84ebada1855c5e6cd15a4a8c61bb`.

## Lot 580 — tests de non-perte

**ÉCRIT — NON EXÉCUTÉ**

Trois tests couvrent :
- un nouveau partage arrivé pendant le staging du lot précédent reste dans l'inbox ;
- seules les URI du lot confirmé sont retirées ;
- un lot qui ne correspond à aucune entrée ne vide pas l'inbox.

Commit : `2cf293533d9d60d8eb6e246c22ef330b2eb21f13`.

## Lot 581 — sérialisation des accès

**AUDITÉ**

La lecture/modification/écriture de l'inbox à la consommation utilise le même verrou que l'ajout d'un partage entrant. Les ajouts concurrents ne peuvent donc pas être écrasés entre la lecture de la dernière valeur et son commit.

Le staging copie toujours les données dans `filesDir/analysis-captures`, synchronise le fichier, puis persiste la file ; l'inbox n'est consommée qu'après vérification de la file durable.

## Lot 582 — validation finale requise

**À FAIRE — appareil réel**

- Partager deux lots rapidement depuis une autre application.
- Simuler un nouveau partage pendant le staging du premier lot.
- Fermer/redémarrer l'application et vérifier que chaque capture reste soit dans l'inbox, soit dans la file durable, sans perte ni doublon.
- Vérifier les autorisations URI réelles des applications émettrices.

## Exécution et sécurité

- Tests ajoutés mais **non exécutés** ; lint/build/Actions/APK **non lancés**.
- Quota Actions et lots K/N réservés.
- Aucune capture réelle, donnée joueur, archive cloud, clé, secret ou migration Supabase modifié.
- `main` non modifiée.
