# Audit parallèle — lots 1893–1912 (16/12/2026)

## Résultat

### 1. Statut de synchronisation visible dans l'écran de sauvegarde
- L'écran `CloudPlayerProfileBackupCard` lit les statuts persistés de `CloudProfileSyncStatusStore`, en les filtrant par UUID du compte actuellement connecté.
- Les états affichés couvrent les sept langues de l'application : FR, EN, DE, TR, RU, ZH et IT.
- Les états distincts sont : en attente, synchronisation, synchronisé, conflit à résoudre et erreur. Un profil sans historique de statut est présenté comme en attente du premier envoi.
- L'action « Actualiser » recharge aussi les statuts locaux. Le statut reste une lecture du dernier état durable disponible ; il n'y a pas encore d'observateur temps réel des changements WorkManager pendant que l'écran reste ouvert.

### 2. Déclenchement après rattachement explicite d'un profil
- Après validation de l'archive, contrôle de l'empreinte, confirmation explicite et commit réussi du marqueur de propriété, `ProfileOwnershipAdoption` programme la file WorkManager du compte.
- Aucun travail n'est programmé si la confirmation, la session, l'archive, le snapshot ou le commit échoue.
- Le Worker revalide ensuite la session et la propriété ; il n'adopte aucun profil de lui-même.
- Le profil actif reste exclu du Worker pour éviter une course avec l'autosave Compose déjà responsable de sa synchronisation. Son transfert vers une file persistante dédiée reste un chantier distinct.

### 3. Tests ajoutés
- Couverture source-level de l'appel WorkManager après commit d'adoption explicite.
- Couverture source-level de la présence des statuts localisés dans l'écran de sauvegarde.
- Les tests existants de statut account-scoped et de Worker restent en place.
- **Tests non exécutés**, conformément à la règle de ne pas lancer de validation globale avant la fin des groupes.

## Limites / suite
- Le statut est actualisé à l'ouverture de l'écran et lors de l'action « Actualiser », pas en direct pendant que l'écran reste ouvert.
- Le profil actif conserve son autosave Compose ; son déplacement vers WorkManager exige une frontière de snapshot et une coordination avec les sauvegardes foreground pour éviter les écritures concurrentes.
- Les captures en attente et les images ne sont pas ajoutées à cette file de profils ; leur synchronisation durable demande un pipeline séparé.
- Aucun test appareil de fermeture forcée, de changement de compte ou de multi-appareil n'a été exécuté.

## Sécurité et validation
- Aucun profil, capture, archive ou session n'a été supprimé ou remplacé par ces changements.
- Aucune donnée, table ou politique Supabase n'a été modifiée.
- Aucun build, test, lint, workflow Actions ou APK n'a été lancé.
- La branche `main` doit rester inchangée ; contrôle effectué séparément après les commits.
