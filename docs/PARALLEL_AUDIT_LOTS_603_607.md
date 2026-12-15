# Lots 603 à 607 — verrou commun des écritures locales et du nettoyage des captures

Branche : `android/rebuild-from-main`

## Lot 603 — verrou unique des opérations de stockage

**AUDITÉ**

`BackupStorageCoordinator` utilise un `ReentrantLock` commun pour sérialiser les opérations durables. Le verrou réentrant permet aux chemins qui appellent une opération protégée depuis une autre opération protégée de ne pas se bloquer eux-mêmes.

## Lot 604 — invalidation des autosauvegardes

**AUDITÉ**

L'allocation des générations de profil et de routine, ainsi que l'invalidation, passent par le même verrou. Une restauration peut donc invalider les générations en attente sans qu'une nouvelle génération se glisse entre l'invalidation et la transaction protégée.

## Lot 605 — écriture du profil

**AUDITÉ**

Le chemin d'autosauvegarde capture l'identifiant du profil et sa génération, prépare le snapshot, puis vérifie sous le verrou que cette génération est toujours la dernière avant le `commit()` des préférences. Une sauvegarde devenue obsolète n'écrase donc pas le snapshot plus récent.

## Lot 606 — nettoyage des captures

**AUDITÉ**

Le nettoyage périodique prend le verrou commun avant de lire les références de la file d'analyse et de supprimer les fichiers orphelins. Le même bloc protège le nettoyage des fichiers temporaires et des JPEG MediaProjection finalisés. Cela évite qu'un snapshot de références périmé supprime une capture publiée concurremment.

## Lot 607 — couverture de concurrence

**AUDITÉ — TESTS EXISTANTS, NON EXÉCUTÉS**

`BackupStorageCoordinatorTest` couvre déjà l'invalidation des générations profil/routine, l'attente d'une allocation pendant un import, l'attente de l'invalidation pendant une section exclusive et la sérialisation de deux opérations concurrentes. Les tests de nettoyage couvrent la conservation des captures référencées, récentes, ou lorsque l'inbox est corrompue/quarantinée.

## Limites restantes

**À FAIRE**

Ces vérifications statiques et tests écrits ne prouvent pas le comportement sur téléphone/tablette après arrêt forcé, manque d'espace, redémarrage ou interruption pendant l'écriture. La validation instrumentée et réelle reste nécessaire avant de déclarer le transfert fiable.

## Exécution et sécurité

- Aucun test, lint, build, GitHub Actions ou APK exécuté.
- Aucun changement de code dans ce lot ; audit documentaire uniquement.
- Aucune donnée joueur, capture, archive cloud, clé, secret ou migration Supabase modifié.
- `main` intacte ; quota Actions et lots K/N réservés.
