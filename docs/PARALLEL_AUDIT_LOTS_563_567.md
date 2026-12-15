# Lots 563 à 567 — restauration cloud et stabilité du stockage

Branche : `android/rebuild-from-main`
Base : `5e169f85e43ad914a569146bd64339a36a0d88ba`

## Lot 563 — confinement du fichier temporaire de restauration cloud

**CORRECTION INTÉGRÉE — TEST AJOUTÉ, NON EXÉCUTÉ**

Dans `SupabaseAuthRepository.downloadPlayerProfileArchive`, la destination doit désormais être un fichier régulier, vide, portant le préfixe `loj-cloud-restore-` et l'extension `.zip`, dont le parent canonique est exactement le cache privé de l'application.

Le contrôle utilise le chemin canonique : une destination extérieure ou un lien qui résout hors du cache est refusé avant le téléchargement. Cela évite d'écrire l'archive privée dans un emplacement arbitraire ou d'écraser un fichier préexistant.

Le test `CloudArchiveSessionIdentityTest` couvre le fichier temporaire autorisé, un fichier hors cache, un nom non conforme et un fichier déjà rempli.

Commit code : `cd20d3c0b7c91b89cbd58592118f6498cb56e7f6`  
Commit test : `43044a949f399ab93072535aeef8985b11f8d89e`

## Lot 564 — intégrité et identité pendant le téléchargement cloud

**AUDITÉ — PROTECTIONS PRÉSENTES, INTÉGRATION À VALIDER**

Le téléchargement :
- rafraîchit la session et vérifie que le chemin appartient à l'utilisateur connecté ;
- contrôle l'identifiant UUID, le nom de l'objet, le SHA-256 annoncé et la taille ;
- borne le flux à la taille annoncée et à la limite maximale ;
- synchronise le fichier sur disque avant de vérifier le SHA-256 ;
- relit l'identité de session après le transfert et refuse de remettre le fichier au flux de restauration si le compte a changé ;
- supprime le fichier partiel en cas d'échec pendant le transfert.

**À FAIRE :** tests réseau contrôlés (coupure, taille tronquée, hash erroné, déconnexion/changement de compte pendant le flux) et validation sur tablette.

## Lot 565 — garde avant restauration ZIP

**AUDITÉ — TESTS ÉCRITS DANS LES LOTS PRÉCÉDENTS, NON EXÉCUTÉS**

`importFromFile` vérifie que la source est dans le cache privé et passe par le verrou exclusif. Les générations d'autosauvegarde sont invalidées avant et après l'import. Le garde final fourni par l'appelant s'exécute sous le même verrou, avant la lecture de l'archive.

Le test existant `importGuardFailureLeavesExistingProfilesAndPreferencesUntouched` vérifie qu'un état de capture/inbox en attente bloque l'import sans modifier les préférences et profils déjà présents.

**À FAIRE :** vérifier sur appareil que toutes les files et inbox réelles sont couvertes par le garde, y compris après redémarrage.

## Lot 566 — concurrence autosauvegarde / restauration

**AUDITÉ — VALIDATION ANDROID EN ATTENTE**

`BackupStorageCoordinator` utilise un `ReentrantLock` commun pour les opérations exclusives, l'attribution des générations et leur invalidation. Cela empêche une ancienne autosauvegarde de redevenir valide pendant une restauration protégée.

**À FAIRE :** test instrumenté avec autosauvegarde réelle, changement de profil et restauration concurrents, puis interruption du processus. Aucun test de ce type n'a été exécuté dans cette série.

## Lot 567 — transfert complet et état des captures

**NON VALIDÉ SUR APPAREIL**

Le ZIP transporte les images référencées par les analyses, mais ne garantit pas les captures encore en attente, les inbox, les fichiers temporaires ou les images non référencées. Le transfert réel téléphone → cloud/ZIP → tablette reste à faire avec vérification de chaque profil, progression Coach, images et ouverture des captures restaurées.

Conserver le téléphone source et ses données jusqu'à validation complète sur la tablette.

## Bilan de la série

- **FAIT :** destination du téléchargement cloud confinée au cache privé, vide et au nom attendu.
- **TEST ÉCRIT :** quatre cas de destination temporaire, non exécuté.
- **AUDITÉ :** contrôles d'identité/intégrité du téléchargement, verrou et garde de restauration.
- **À FAIRE :** tests réseau, concurrence, redémarrage et validation réelle du transfert.
- **NON EXÉCUTÉ :** tests, lint, build, GitHub Actions et APK.
- Aucune donnée joueur, capture réelle, archive cloud, clé, secret ou migration Supabase distante modifiée.
- `main` reste intact ; quota Actions et lots K/N réservés à la validation finale.
