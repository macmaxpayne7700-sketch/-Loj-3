# Lots 583 à 587 — garde-fous du nettoyage des captures MediaProjection

Branche : `android/rebuild-from-main`  
Base vérifiée : `0d7b553b0db02cf3afc1f4cbb4da4d1268658655`

## Lot 583 — protection des captures référencées par l'inbox

**ÉCRIT — NON EXÉCUTÉ**

Ajout d'un test Robolectric qui crée une ancienne image générée dans `filesDir/captures`, la référence depuis l'inbox persistée `pending_screen_captures_profile-main`, puis vérifie que le nettoyage ne la supprime pas.

## Lot 584 — abstention en cas d'inbox malformée

**ÉCRIT — NON EXÉCUTÉ**

Ajout d'un test vérifiant qu'une inbox JSON endommagée empêche le nettoyage de supprimer des captures. Le nettoyage doit préférer conserver des fichiers potentiellement orphelins plutôt que risquer la perte d'une capture encore nécessaire.

## Lot 585 — abstention après mise en quarantaine

**ÉCRIT — NON EXÉCUTÉ**

Ajout d'un test vérifiant qu'une clé de quarantaine `pending_screen_captures_corrupt_backup_*` bloque le nettoyage. La présence d'une sauvegarde de corruption est traitée comme un signal qu'une récupération reste nécessaire.

Commit tests : `8b2895943ebb59662201466dbf16ffc4020af8ef`.

## Lot 586 — verrouillage commun

**AUDITÉ**

Le nettoyage est lancé sous `BackupStorageCoordinator.withExclusive`, comme la publication des captures, la mise à jour des files et les opérations de sauvegarde. Il lit les références avant de supprimer les fichiers anciens ; les opérations concurrentes ne peuvent donc pas modifier la file pendant cette fenêtre critique.

## Lot 587 — périmètre et validation

**AUDITÉ / À FAIRE**

Le nettoyage cible uniquement les fichiers réguliers générés `capture_<timestamp>_<suffix>.jpg` directement dans le répertoire privé `filesDir/captures`, non référencés et âgés de plus de 24 heures. Les captures récentes, les noms non générés et les fichiers référencés sont préservés.

À valider lors de la campagne finale : exécution des nouveaux tests, puis test appareil avec capture en attente, redémarrage et vérification de conservation.

## Exécution et sécurité

- Tests ajoutés mais **non exécutés** ; lint/build/Actions/APK **non lancés**.
- Quota Actions et lots K/N réservés.
- Aucune capture réelle, donnée joueur, archive cloud, clé, secret ou migration Supabase modifié.
- `main` non modifiée.
