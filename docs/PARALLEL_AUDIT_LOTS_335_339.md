# Lots 335 à 339 — import ZIP des images passé en staging fichier

Branche : android/rebuild-from-main
Fichier principal : android/app/src/main/java/com/landsofjail/assistant/data/PlayerProfileBackupArchive.kt
Tests : android/app/src/test/java/com/landsofjail/assistant/data/PlayerProfileBackupArchiveTest.kt

Commits principaux :
- 10b5dc93b4ac366c1f134fbcba091cc1c47fa95f — modèle d'entrées ZIP séparant métadonnées et images sur disque ;
- 8ff4a0868a252564ea5d3718af2e1b0ff0274f44 — restauration depuis les fichiers temporaires, hash et copie synchronisée ;
- 342f6428334cdb6330bf9a167abff4d5fa63a155 — lecture ZIP et décompression des images en streaming ;
- e6948f020af05872971493c542058fae0b35aee4 / 98500db5f10806a07137fb33a5c780facb699280 — durcissements de construction et flux ;
- 6538ea2e7f131b5194b3e12a0bf108397ef37907 / 0319632380e49b6328c3f420961b380bf98d2cc5 / eb6041504ed1a4226a032c2eb88e839c7feba082 — tests de nettoyage.

| Lot | Travail | Statut |
|---|---|---|
| 335 | Modèle d'import séparant manifest/profiles (petites métadonnées en mémoire) et captures (fichiers privés temporaires). | CODE FAIT — non testé |
| 336 | Décompression des captures par blocs de 8 Kio vers des fichiers temporaires ; SHA-256 incrémental, fd.sync, limite 32 Mio/image et 160 Mio cumulés. | CODE FAIT — non testé |
| 337 | Contrôle du répertoire central, des en-têtes locaux, chemins, doublons, nombre d'entrées, tailles et empreintes conservé. | CODE FAIT — non testé |
| 338 | Restauration depuis fichier temporaire, synchronisation du fichier de destination, vérification hash, renommage et rollback de préférences conservés ; staging supprimé en finally et récupérable après arrêt du processus. | CODE FAIT — non testé |
| 339 | Tests ajoutés pour nettoyage après import réussi, nettoyage après échec tardif et suppression des temporaires export/import interrompus au démarrage. | TESTS AJOUTÉS — non exécutés |

## État du streaming

Les captures ne sont plus conservées en ByteArray par readArchive(). Seuls manifest.json (plafond 1 Mio) et profiles.json (plafond 16 Mio) restent en mémoire. L'archive source est toujours d'abord copiée dans un ZIP temporaire privé plafonné à 160 Mio pour permettre la validation du répertoire central avant l'import.

Le format ZIP versionné n'a pas été modifié. Les images sont encore copiées sur disque vers le dossier final avant publication atomique des profils ; les protections d'intégrité et de rollback restent en place.

## Validation / risques

- Lecture statique des références et des chemins d'entrée/sortie après modifications ; aucune compilation ne confirme encore le code.
- Aucun test/build/Actions/APK exécuté. Les tests ajoutés et existants restent à exécuter pendant la phase finale autorisée.
- Aucun profil, capture source, préférence joueur, compte, secret ou donnée Supabase distante modifié.
- main et branches historiques intacts ; lots K et N réservés.
