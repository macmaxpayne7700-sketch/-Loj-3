# Lots 305 à 309 — audit de préparation du ZIP streaming

Branche : android/rebuild-from-main
Fichiers lus :
- android/app/src/main/java/com/landsofjail/assistant/data/PlayerProfileBackupArchive.kt
- android/app/src/test/java/com/landsofjail/assistant/data/PlayerProfileBackupArchiveTest.kt
- docs/PARALLEL_AUDIT_LOTS_210_214.md
- docs/PARALLEL_AUDIT_LOTS_295_299.md

Aucun code ZIP modifié dans cette série. Aucun test/build/Actions/APK exécuté.

## Résultat par lot

| Lot | Contrôle | Constat | Statut |
|---|---|---|---|
| 305 | Export des images | readImage() charge chaque capture entière dans un ByteArrayOutputStream, puis garde les images uniques dans imageBytes. | LIMITE MÉMOIRE CONFIRMÉE |
| 306 | Construction ZIP et empreintes | entries crée une seconde map de ByteArray ; les checksums recalculent les empreintes depuis les tableaux complets. Le ZIP final est ensuite construit depuis ces entrées. | LIMITE MÉMOIRE CONFIRMÉE |
| 307 | Import | readArchive() valide d'abord le ZIP physique, le central directory, les noms et les doublons, mais retourne ensuite Map<String, ByteArray> ; toutes les captures sont donc retenues en mémoire avant extraction. | LIMITE MÉMOIRE CONFIRMÉE |
| 308 | Publication sûre | Les images sont ensuite écrites en .tmp, synchronisées, hashées et renommées avant le commit des préférences ; le rollback et la conservation des fichiers utiles en cas de rollback impossible sont des invariants à préserver. | GARDE-FOUS EXISTANTS À PRÉSERVER |
| 309 | Couverture de tests | Les tests couvrent notamment ZIP tronqué, padding physique, traversal, doublons, incohérence local/central, images identiques, import refusé et rollback. Aucun test ne prouve encore un plafond de mémoire ni une export/import streaming pour des lots proches de 32/160 Mio. | COUVERTURE PARTIELLE — TESTS À AJOUTER |

## Décision technique confirmée

Le refactor doit conserver les spécifications déjà consignées dans les lots 210–214 et 295–299 :
- export images vers fichiers temporaires privés en blocs de 8 Kio, hash simultané, limite 32 Mio/image ;
- manifeste et JSON profils bornés en mémoire uniquement (1 Mio / 16 Mio) ;
- ZIP final inférieur ou égal à 160 Mio, taille calculée en Long ;
- import en deux phases : prévalidation complète puis publication ;
- validation des noms locaux/centraux, chemins, doublons, hashes et références ;
- aucune référence profil publiée avant la durabilité et la vérification des images ;
- rollback strict des préférences, sans nettoyage destructeur si le rollback échoue ;
- conservation du format ZIP versionné et des données multi-profils.

Le test appPrivateCloudArchiveExportAndImportUseDirectFileStreams vérifie le parcours de fichier privé, mais ne prouve pas l'absence de ByteArray pour les images : le chemin appelle toujours le même export/import ZIP.

## Suite

Le refactor est justifié, mais il touche le chemin critique de transfert. Il doit être effectué en petits changements isolés, en commençant par l'export image, puis l'import image, avec tests unitaires dédiés non exécutés avant la phase finale autorisée. Ne pas modifier le format ni les invariants de restauration.

## Sécurité / exécution

Aucune donnée joueur, archive existante, capture, compte, secret ou donnée Supabase modifié. main et les branches historiques intacts. Lots K et N réservés.
