# Lots 295 à 299 — spécification du refactor ZIP streaming

Branche : `android/rebuild-from-main`
Fichier audité : `android/app/src/main/java/com/landsofjail/assistant/data/PlayerProfileBackupArchive.kt`.
Spécification préparatoire basée sur les fonctions export/import actuelles. Aucun code ZIP modifié, aucun test/build/Actions/APK exécuté.

## Lot 295 — export images sans ByteArray
**À FAIRE — SPÉCIFICATION DÉFINIE.**

Remplacer `ImageBytes(entryName, bytes)` par une référence de fichier temporaire :
- copier chaque URI source vers un fichier temporaire privé en blocs de 8 KiB ;
- compter les octets et refuser au-delà de 32 Mio/image ;
- calculer SHA-256 pendant la copie ;
- nommer l'entrée `images/<sha256>.bin` ;
- dédupliquer par SHA-256, pas par URI ;
- si deux URI ont le même hash, réutiliser le même fichier temporaire ;
- supprimer les temporaires dans `finally`, sauf si l'archive finale dépend encore d'eux.

Ne jamais charger toutes les images en RAM ni recalculer une liste complète de noms distincts à chaque insertion.

## Lot 296 — manifeste et checksums streaming
**À FAIRE — SPÉCIFICATION DÉFINIE.**

- Encoder uniquement `profiles.json` en mémoire, dans sa limite de 16 Mio.
- Calculer son SHA-256.
- Construire le manifeste à partir des entrées (nom, taille, hash), sans garder les octets image.
- Garder le manifeste inférieur à 1 Mio et l'archive totale inférieure à 160 Mio.
- Écrire le manifeste puis `profiles.json` et les images en flux vers `ZipOutputStream`.
- Calculer la taille totale avec des compteurs Long et contrôles de dépassement.
- Vérifier le ZIP fermé, son SHA-256, puis le flux exact écrit vers SAF/fichier.

## Lot 297 — import en deux phases
**À FAIRE — SPÉCIFICATION DÉFINIE.**

Phase A, validation/staging :
- copier la source ZIP vers un fichier temporaire borné à 160 Mio ;
- valider central directory, nombre d'entrées, noms, chemins, doublons et tailles ;
- streamer chaque image vers un fichier temporaire privé avec compteur et SHA-256 ;
- garder uniquement `manifest.json` et `profiles.json` en mémoire ;
- comparer la liste des entrées locales et centrales ;
- vérifier tous les checksums et références image du payload.

Phase B, publication :
- seulement après validation complète, déplacer les images temporaires vers leurs noms hashés finaux ;
- synchroniser les fichiers avant publication ;
- construire les profils avec URI locales définitives ;
- effectuer le commit atomique SharedPreferences ;
- en cas d'échec, rollback exact ; si rollback impossible, conserver toutes les images nécessaires à la récupération.

## Lot 298 — compatibilité, reprise et nettoyage
**À FAIRE — GARDE-FOUS À PRÉSERVER.**

Le refactor ne doit pas changer le format ZIP versionné ni la sémantique :
- profils multiples et profil actif ;
- images dédupliquées ;
- routines et minuteries ;
- progression Coach, SvS, objectifs, Gorilla et identifiant Alliance non secret ;
- migration des préférences historiques ;
- exclusions des jetons, secrets et données privées locales non exportables ;
- absence de fusion avec l'état destination ;
- invalidation des autosaves avant/après import.

Les fichiers temporaires abandonnés doivent être nettoyés uniquement après un délai prudent, sous le verrou de stockage, sans toucher les images référencées par les profils.

## Lot 299 — matrice de tests du ZIP streaming
**À FAIRE — AVANT BUILD FINAL.**

Tests unitaires :
1. export zéro image / une image / même image via deux URI / 1 000 images ;
2. image 32 Mio et dépassement 32 Mio ;
3. archive proche de 160 Mio et dépassement ;
4. URI inaccessible, disque plein, lecture interrompue ;
5. entrée dupliquée, chemin malveillant, central directory absent/incohérent ;
6. hash image/manifeste incorrect ;
7. import échoué avant publication, pendant écriture image et pendant commit profil ;
8. rollback réussi et rollback échoué avec conservation des images ;
9. redémarrage avec temporaires orphelins ;
10. comparaison exacte du rapport et des profils après export/import.

Tests instrumentés téléphone/tablette requis ensuite. Les tests ne sont pas exécutés à ce stade.

## Prochaine vague
- 300–304 : compléter les gardes d'identité sur les actions Alliance manuelles.
- 305–309 : audit de la couverture du catalogue de progression.
- 310–314 : comparaison des écrans/fonctions avec l'ancien dépôt.

Aucune donnée joueur ou distante modifiée. `main` intacte. Lots K et N réservés à la validation finale.
