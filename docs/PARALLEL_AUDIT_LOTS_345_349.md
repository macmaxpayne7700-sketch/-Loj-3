# Lots 345–349 — reprise des sauvegardes cloud après interruption

Branche : `android/rebuild-from-main`.

## Lot 345 — fenêtre d'interruption avant l'état TUS

- **AUDITÉ** : l'archive cloud est créée dans `noBackupFilesDir` afin de survivre à la mort du processus et permettre une reprise TUS.
- **RISQUE CONFIRMÉ** : si le processus s'arrête après la création du ZIP mais avant l'enregistrement durable de l'état TUS, un fichier ZIP sans checkpoint peut rester orphelin.
- **FAIT / CORRIGÉ** : le parcours de nouvelle sauvegarde nettoie ces archives abandonnées uniquement après que `resumePendingPlayerProfileArchiveUpload()` a confirmé l'absence de transfert en attente.

## Lot 346 — nettoyage ciblé et stockage privé

- **FAIT** : ajout de `cleanupAbandonedCloudBackupArchives(context)`.
- **GARDE-FOU** : le nettoyage cible uniquement les fichiers réguliers du répertoire privé `noBackupFilesDir`, avec le préfixe `loj-profile-backup-cloud-` et le suffixe `.zip`.
- **GARDE-FOU** : vérification du parent canonique pour ne pas suivre un fichier pointant hors du répertoire privé.
- **GARDE-FOU** : aucun nettoyage n'est appelé si un transfert TUS est en attente ou si la lecture de son état échoue ; la reprise conserve alors son fichier source.

## Lot 347 — reprise et intégrité TUS

- **AUDITÉ / COMPORTEMENT EXISTANT** : l'état de reprise est chiffré AES-GCM et enregistré par `commit()`; il contient compte, chemin privé, taille, SHA-256, URL TUS et offset.
- **AUDITÉ / COMPORTEMENT EXISTANT** : la reprise exige le même compte, vérifie le chemin sous `noBackupFilesDir`, la taille et le SHA-256 avant de poursuivre.
- **AUDITÉ / COMPORTEMENT EXISTANT** : si le serveur a finalisé l'objet avant l'arrêt, le parcours recherche l'objet correspondant avant de relancer le transfert.
- **À FAIRE** : tests d'intégration réseau simulant arrêt après création du checkpoint, après création de session TUS, pendant l'envoi d'un bloc et après finalisation distante.

## Lot 348 — test du nettoyage des orphelins

- **FAIT / TEST AJOUTÉ, NON EXÉCUTÉ** : un test vérifie qu'un ZIP abandonné au nom généré est supprimé, tandis qu'un ZIP utilisateur sans ce préfixe et un fichier temporaire au suffixe différent sont conservés.
- **À FAIRE** : test UI/intégration prouvant qu'un checkpoint TUS présent empêche tout nettoyage avant reprise.

## Lot 349 — validation finale et limites

- **FAIT / ÉCRIT NON EXÉCUTÉ** : correction, intégration UI et test unitaire consignés.
- **NON EXÉCUTÉ** : compilation Kotlin, tests Robolectric, test réseau TUS, test d'arrêt brutal et essai sur téléphone/tablette.
- **RÉSERVÉ À K/N** : validation complète et APK final ; aucun quota Actions consommé ici.
- Aucun profil, capture source, ZIP utilisateur, compte, secret, token ou donnée distante Supabase modifié/supprimé.
- `main` reste intacte.

## Commits

- `5376438a` — nettoyage ciblé des ZIP cloud abandonnés.
- `1635bed3` — appel du nettoyage après confirmation qu'aucune reprise TUS n'est en attente.
- `4c5d53bc` — test unitaire du nettoyage ciblé.
