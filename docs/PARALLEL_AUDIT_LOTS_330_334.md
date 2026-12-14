# Lots 330 à 334 — première étape ZIP streaming (export des images)

Branche : android/rebuild-from-main
Fichier principal : android/app/src/main/java/com/landsofjail/assistant/data/PlayerProfileBackupArchive.kt
Tests : android/app/src/test/java/com/landsofjail/assistant/data/PlayerProfileBackupArchiveTest.kt

Commits code :
- 965af157c0d7b7afeb0ddb2bce3c7d82c5e7fd58 — images exportées via fichiers privés temporaires et entrées ZIP en streaming ;
- 581e6d93506d6958fee454d3023f2a5290e56761 — suppression sûre des fichiers temporaires après échec/arrêt du processus ;
- 42caa77dbaac717d76a6adcb6de962bcb2a24d1d — extraction du copieur borné et hash SHA-256 ;
- 3ba8b9eda6b664bc17984e62e94bfca9be1ebb42 — fermeture du flux source et nettoyage si l'URI est inaccessible ;
- 2eb785c0b0cf92b245512e8088ee707a27237f99 — tests unitaires ajoutés.

| Lot | Travail | Statut |
|---|---|---|
| 330 | Export image : lecture en blocs de 8 Kio vers un fichier temporaire privé, hash SHA-256 incrémental, sync disque, plafond 32 Mio/image. | CODE FAIT — non testé |
| 331 | Déduplication par empreinte : une seule image temporaire conservée par contenu identique ; plafonds d'images et de taille totale maintenus. | CODE FAIT — non testé |
| 332 | Écriture ZIP : les images sont copiées depuis leurs fichiers temporaires directement dans ZipOutputStream ; seul le JSON des profils et le manifeste restent en mémoire. Le format versionné est conservé. | CODE FAIT — non testé |
| 333 | Nettoyage : suppression des fichiers temporaires à la fin de l'export ; nettoyage de récupération au démarrage limité au préfixe exact loj-export-image-*.tmp. | CODE FAIT — non testé |
| 334 | Tests du copieur : copie multi-blocs + SHA-256 + refus au-delà du plafond avec suppression du fichier partiel. | 2 TESTS AJOUTÉS — non exécutés |

## Limite restante prioritaire

L'import ZIP reste encore en mémoire : readArchive() retourne Map<String, ByteArray> et charge les images avant leur extraction. Le chantier n'est donc pas terminé. La prochaine étape doit transformer l'import en validation/staging fichier par fichier, sans changer les contrôles du répertoire central, des chemins, des doublons, des hashes, des références, du commit atomique ou du rollback.

## Sécurité / exécution

Aucun test/build/Actions/APK exécuté. Aucun compte, secret, capture source, profil, préférence joueur ou donnée Supabase distante modifié. Les fichiers temporaires sont privés et supprimés après export ou au nettoyage de récupération. main et branches historiques intacts ; lots K et N réservés.
