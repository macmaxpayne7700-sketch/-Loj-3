# Lot 441 — réévaluation du flux ZIP et de la mémoire

Branche : `android/rebuild-from-main`.
Fichier principal : `android/app/src/main/java/com/landsofjail/assistant/data/PlayerProfileBackupArchive.kt`.
Blob observé : `b43fedd89b4d169e95552a65034fea1a0091ffd1`.
Test principal : `android/app/src/test/java/com/landsofjail/assistant/data/PlayerProfileBackupArchiveTest.kt`.

## Résultat de l'audit statique

Le point historique « les images sont conservées en ByteArray puis dupliquées dans une map entries » n'est plus exact pour l'implémentation actuelle.

### Export
- Chaque image source est copiée par blocs de 8 Kio vers un fichier temporaire privé avec SHA-256 incrémental et synchronisation disque.
- La map `imageBytes` contient des références `ImageFile(entryName,file,length)`, pas les octets complets des images.
- Les images sont ajoutées au ZIP depuis leur fichier avec `InputStream.copyTo(zip,8192)`.
- Le manifeste et le JSON des profils restent en mémoire, avec plafonds respectifs de 1 Mio et 16 Mio.
- Le ZIP complet est préparé en cache privé, relu et comparé par SHA-256 avant publication vers la destination choisie.

### Import
- La source est copiée dans un ZIP temporaire privé via `MaxBytesInputStream`, qui bloque les dépassements physiques même après la fin des entrées ZIP.
- `ZipFile` vérifie le répertoire central ; le parcours `ZipInputStream` compare ensuite les noms des entrées locales et centrales.
- Les images sont extraites par blocs vers des fichiers temporaires privés avec SHA-256 incrémental ; elles ne sont pas conservées en ByteArray.
- Seuls `manifest.json` et `profiles.json` sont conservés en mémoire, sous plafonds.
- Les images sont recopiées vers leur dossier durable, synchronisées, vérifiées puis renommées avant que les références de profil ne soient publiées.
- Les entrées sont vérifiées par rapport au manifeste avant l'application des profils.

### Limite résiduelle
Le parcours n'est pas un streaming « source vers destination » de bout en bout : l'import conserve d'abord le ZIP complet en cache, puis les images extraites dans des fichiers temporaires jusqu'à validation. Cela augmente l'espace disque temporaire nécessaire, mais évite de charger toutes les images en mémoire. L'export suit aussi une phase de préparation ZIP avant publication. Ne pas supprimer ces phases de staging sans conserver la validation globale et l'atomicité.

## Couverture de tests repérée (écrite, non exécutée)
Le test `PlayerProfileBackupArchiveTest` contient notamment :
- limite physique de l'archive et rejet du padding final ;
- impossibilité de contourner la limite par `skip`, `mark/reset` ou lecture en blocs ;
- export/import cloud par fichiers directs ;
- vérification SHA-256 et rejet d'une archive modifiée ;
- préservation des sources Coach historiques après migration/export ;
- restauration des profils et images ;
- refus d'une archive incomplète ou de données historiques en quarantaine.

Ces tests sont présents dans le fichier, mais leur exécution n'a pas été lancée.

## Décision pour le registre maître
- Reclasser l'affirmation « deux maps d'images ByteArray » comme obsolète pour le code actuellement observé.
- Marquer l'export/import ZIP comme « code présent » pour le staging image en flux et les plafonds.
- Garder ouverts les tests de panne, pression disque/mémoire, interruptions, rollback, et l'essai réel téléphone source → tablette cible.
- Ne pas déclarer P0.6/P0.7/P0.8 terminés sur la seule lecture du code.

Aucun code, profil, archive, capture ou préférence modifié. Aucun test, build, workflow Actions ou APK lancé.
