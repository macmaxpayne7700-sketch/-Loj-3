# Lots 1933–1952 — file de synchronisation cloud

Date : 16/12/2026  
Branche : `android/rebuild-from-main`  
Périmètre : `CloudProfileAutoSyncWorker.kt`, `CloudProfileAutoSyncWorkerWiringTest.kt`, `LandsOfJailApp.kt`, `CLOUD_BACKUP_AUDIT.md`.

## Modifications

- Remplacement de `ExistingWorkPolicy.KEEP` par `ExistingWorkPolicy.APPEND_OR_REPLACE` pour le travail unique de synchronisation par compte.
- Une demande de synchronisation arrivée alors qu'une exécution est déjà active est conservée comme exécution suivante au lieu d'être écartée. Cela évite de perdre un signal de reprise qui arrive pendant un transfert.
- Ajout d'une assertion source-level pour verrouiller cette politique et son commentaire explicatif.
- Mise à jour de l'audit cloud avec le périmètre exact et les limites encore ouvertes.

## Vérification du flux actif

Le code de `LandsOfJailApp.kt` confirme que le profil actif est actuellement sauvegardé localement sous le verrou/génération, puis envoyé directement depuis l'effet autosave Compose après un délai de stabilisation. Les profils secondaires explicitement possédés sont traités par le Worker. Le Worker exclut donc volontairement le profil actif pour éviter une course entre deux écritures distantes.

Cette passe **ne prétend pas** avoir migré le profil actif vers WorkManager ni ajouté une reprise persistante à ses échecs. Cette évolution exige une coordination explicite entre génération locale, état durable, CAS distant et autosave Compose ; la faire sans cette conception risquerait les conflits ou l'envoi d'un snapshot périmé.

## Sécurité et limites

- UUID du compte uniquement dans les données WorkManager ; aucun jeton n'est stocké dans la demande.
- Vérification de la session et de l'ownership conservée avant envoi.
- Profils invités/non revendiqués inchangés ; aucune adoption implicite.
- Aucun profil, capture, archive ou session supprimé.
- Aucune donnée Supabase modifiée.

## État des validations

- Tests source-level : ajoutés, **non exécutés** conformément à la consigne de différer la validation globale.
- Build, lint, GitHub Actions et APK : **non lancés**.
- Branche `main` inchangée lors du contrôle initial : `592b02bbe25cf575beaa6bb1983b6cbb95f3465a`.

## Suite technique

Concevoir une file persistante déclenchée à chaque commit local des profils secondaires, puis une reprise WorkManager pour le profil actif avec une seule voie d'écriture distante à la fois. Préserver la protection CAS, les statuts par compte/profil et les sept langues.
