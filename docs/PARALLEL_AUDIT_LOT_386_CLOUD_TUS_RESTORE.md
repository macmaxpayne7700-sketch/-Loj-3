# Lot 386 — Reprise TUS, archivage cloud et restauration téléphone → tablette

Date : 14 décembre 2026  
Branche : `android/rebuild-from-main`  
Révision auditée : `5144d17b3fb2c3302c64d5e0046f9efa5937d587`

## Périmètre contrôlé

- `CloudPlayerProfileBackupCard.kt` : déclenchement de l'export, reprise avant nouvel export, affichage des sauvegardes, téléchargement et confirmation de restauration.
- `SupabaseAuthRepository.kt` : verrou global d'upload, état TUS chiffré, validation de l'identité, reprise des offsets, upload par blocs, listing et téléchargement avec SHA-256.
- `PlayerProfileBackupArchive.kt` : emplacement durable de l'archive source, nettoyage local des exports abandonnés et import ZIP sous verrou.

## Constats confirmés

1. **Source de reprise durable** : `exportToCacheFile` crée le ZIP dans `noBackupFilesDir`, cohérent avec le contrôle de chemin imposé à l'upload et à la reprise. Le fichier est donc conservé à travers une mort du processus et exclu de la sauvegarde Android.
2. **Pas de second export si une reprise existe** : le bouton ZIP appelle d'abord `resumePendingPlayerProfileArchiveUpload()`. Le nettoyage des anciens ZIP locaux n'est exécuté qu'en l'absence d'état TUS en attente.
3. **État TUS protégé** : compte, chemin d'objet, SHA-256, chemin local, taille, URL TUS et offset sont chiffrés AES/GCM dans les préférences privées. L'URL est limitée au domaine Storage attendu, HTTPS, chemin TUS et sans redirection automatique.
4. **Reprise liée au compte d'origine** : l'identité active doit correspondre au compte de l'état en attente. Le fichier local doit rester dans `noBackupFilesDir`, avoir la taille annoncée et retrouver le même SHA-256.
5. **Offset serveur faisant autorité** : lors d'une reprise, l'offset est interrogé auprès du serveur. Après erreur réseau/HTTP, le code reconsulte l'offset avant de réémettre un bloc ; il n'avance pas sur la seule base d'un envoi local.
6. **Fenêtre de fin couverte** : si le serveur a finalisé l'objet mais que le processus s'est arrêté avant l'effacement de l'état local, la reprise recherche le même chemin et la même empreinte dans les archives existantes avant de renvoyer le fichier.
7. **Restauration** : le téléchargement est limité à 160 Mio, vérifie taille et SHA-256 avant de transmettre le ZIP à l'import. L'import vérifie les entrées ZIP et les références d'images, puis remplace les données locales sous `BackupStorageCoordinator`, avec rollback des préférences en cas d'échec.
8. **Protection locale** : les opérations cloud ne suppriment pas les profils du téléphone. Le bouton de restauration ZIP avertit explicitement que les profils, routines et données de progression de la tablette seront remplacés après confirmation.

## Point restant — nettoyage Storage

Quand l'URL TUS est confirmée expirée (HTTP 404/410), le client crée un nouvel objet immuable avec un nouveau chemin et conserve le même ZIP source et son SHA-256. L'ancien objet TUS partiel peut alors rester dans le bucket : le client ne dispose pas ici d'une suppression distante ciblée et sûre de cet objet abandonné.

Ce point est une **fuite potentielle d'espace Storage**, pas une perte de données locales ni une corruption du transfert. Il ne faut pas supprimer globalement des objets du bucket. Une correction exige une voie serveur autorisée, limitée au propriétaire et au chemin exact de l'objet expiré, puis une vérification des règles RLS/politiques du bucket. Aucune modification Supabase n'a été effectuée.

## Résultat

- Audit statique du parcours de reprise et restauration : effectué.
- Défaut bloquant certain côté client : non identifié.
- Point de maintenance à traiter : purge ciblée des objets TUS incomplets expirés.
- Tests instrumentés, tests unitaires, transfert réel téléphone/tablette et restauration réelle : non exécutés.
- GitHub Actions, build APK, quota et Supabase : non touchés.

## Validation encore nécessaire (lot K / essai appareil)

- Interrompre le transfert pendant un bloc puis reprendre après fermeture forcée de l'application.
- Reprendre avec le compte d'origine, puis vérifier le refus avec un autre compte.
- Simuler URL TUS expirée et confirmer que le nouvel upload garde la même empreinte.
- Télécharger une archive et vérifier le rejet d'une taille ou empreinte altérée.
- Restaurer sur une tablette de test et comparer profils, Coach, routines, alliance, captures et images avant/après.
