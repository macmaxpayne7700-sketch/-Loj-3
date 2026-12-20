# Lots 429–430 — contrôle croisé ZIP, sauvegarde cloud et reprise

Branche auditée : `android/rebuild-from-main`  
Révision auditée : `4024de764c9a1bbee33312b83628b516ba0bb080`  
Périmètre : lecture du code uniquement ; aucune donnée utilisateur ou Supabase modifiée.

## Lot 429 — intégrité du conteneur ZIP et nettoyage des images temporaires

Fichiers examinés :
- `PlayerProfileBackupArchive.kt`
- `PlayerProfileBackupArchiveTest.kt`

Constats confirmés dans le code :
- Le flux source est d'abord copié dans un fichier privé temporaire via `MaxBytesInputStream`, avec plafond physique de 160 Mio.
- Le ZIP est ouvert par `ZipFile` pour exiger un répertoire central lisible, entre 2 et `MAX_ENTRIES` entrées, sans noms dupliqués.
- Le flux des en-têtes locaux est ensuite lu par `ZipInputStream`; les noms et le nombre d'entrées locales doivent correspondre exactement au répertoire central.
- Les chemins absolus, séparateurs Windows, segments contenant `..`, répertoires et noms inattendus sont refusés.
- Les métadonnées et images ont des plafonds distincts ; les images sont écrites dans des fichiers temporaires avec SHA-256.
- Si la lecture échoue avant le retour de `StagedArchiveEntries`, les images temporaires déjà créées sont supprimées. Après lecture réussie, `entries.cleanup()` est exécuté dans le `finally` de l'import.

Limite restante :
- Ces protections statiques ne remplacent pas des essais avec des ZIP malformés et des interruptions réelles sur appareil. Les tests existants n'ont pas été exécutés dans cet audit.

## Lot 430 — cohérence du lot de synchronisation cloud

Fichiers examinés :
- `CloudPlayerProfileBackupCard.kt`
- `SupabaseAuthRepository.kt`

Constats confirmés :
- Le lot cloud est préparé sous `BackupStorageCoordinator.withExclusive`, depuis les profils persistés relus dans SharedPreferences, et non depuis la liste Compose potentiellement périmée.
- Tous les profils sont validés avant le premier envoi : quantité, identifiants, noms, rattachement explicite au compte, contenu et taille maximale de 750 Ko par profil.
- Les captures sont volontairement retirées du JSON cloud (`imageUriString = ""`). Les données de progression Coach sont ajoutées par profil.
- Les écritures cloud sont séquentielles, une ligne par profil, avec conflit résolu sur `user_id,profile_id`. Il ne s'agit donc pas d'une transaction atomique multi-profils.
- L'interface distingue l'interruption après un envoi partiel de l'échec de rafraîchissement après l'envoi complet. Une relance met à jour les mêmes identifiants au lieu de créer de nouveaux profils.

Conséquence opérationnelle :
- Une sauvegarde cloud partielle peut exister si le réseau coupe entre deux profils. Le message indique le nombre déjà synchronisé ; l'utilisateur doit relancer l'envoi après actualisation.
- Le ZIP reste le format de transfert complet entre appareils pour les images liées aux analyses et les données locales de routines/minuteries. Le cloud profil ne doit pas être présenté comme un clone complet du téléphone.

## Validation et suites

- Aucun code fonctionnel modifié dans ces deux lots.
- Aucun test, build, workflow Actions ou APK lancé.
- Aucune opération sur les comptes cloud, aucune suppression de fichier utilisateur.
- À réaliser dans le groupe K : exécuter les tests ciblés ZIP (ZIP tronqué, entrées locales/centrales divergentes, doublons, limites de taille, interruption de staging) et les tests de synchronisation partielle / relance idempotente.
- À réaliser sur appareils : transfert téléphone → tablette avec captures, routines, Coach et Alliance, puis vérification des données avant toute décision de désactivation du téléphone source.
