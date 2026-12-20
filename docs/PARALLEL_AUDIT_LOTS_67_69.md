# Lots 67–69 — vérification croisée et approfondissement (14/12/2026)

Branche : `android/rebuild-from-main`
Périmètre : lecture des appelants Android et du code Edge/Supabase. Aucun test, build, workflow Actions, APK ou transfert réel lancé.

## Lot 67 — adoption du profil : rectification du Lot 60 (P0/P2)
**AUDITÉ — GARDE-FOU DÉJÀ PRÉSENT AU POINT D'ENTRÉE ; PAS DE CORRECTIF NÉCESSAIRE SUR CE CONSTAT.**
- Le Lot 60 avait conclu à tort que l'adoption ne prenait pas le verrou de session, car l'analyse s'était arrêtée à `ProfileOwnershipAdoption.adoptAfterVerifiedBackup()`.
- Vérification du véritable appelant dans `LandsOfJailApp.kt` : le lancement de l'adoption est déjà enveloppé dans `authRepository.withSessionLock { ... }`. À l'intérieur, il passe ensuite sur `Dispatchers.IO`, puis appelle la fonction qui prend `BackupStorageCoordinator.withExclusive`.
- L'ordre effectif est donc **session → stockage profil**, identique au chemin de restauration cloud qui acquiert également le verrou de session avant le verrou de stockage.
- `withSessionLock()` utilise le même `sessionRefreshMutex` que sign-in, refresh et sign-out. Le callback `currentSession()?.user_id` est donc évalué pendant la section protégée et le verrou reste détenu jusqu'au commit du marqueur.
- **Rectification de statut :** le risque de bascule de compte pendant l'adoption décrit au Lot 60 n'est pas confirmé sur le chemin UI réel. Le helper isolé n'impose pas lui-même le verrou, mais son appelant actuel le fait. Toute nouvelle voie d'appel devra conserver cet ordre.
- **À TESTER au lot K :** test d'intégration du chemin appelant complet, bascule/sign-out concurrents, annulation et commit de marqueur. Les tests existants du helper seul ne prouvent pas à eux seuls le verrouillage de l'appelant.
- Aucun code applicatif modifié.

## Lot 68 — Alliance : RPC et protection du leadership (P5.7)
**AUDITÉ — DÉPART/EXPULSION TOUJOURS ABSENTS ; MODÈLE DE TRANSFERT R5 EXISTANT À RÉUTILISER.**
- Le repository Android contient les opérations de création, invitations, demandes d'adhésion, gestion des rangs et transfert R5, mais aucune méthode `leaveAlliance` ou `removeAllianceMember`.
- Les migrations inspectées confirment un RPC de création atomique R5, un transfert R5 qui verrouille la ligne `alliances` (`FOR UPDATE`), exige le R5 courant, vérifie que le successeur est déjà R4, puis met à jour les rangs et `created_by` dans la même transaction.
- Le RPC de revue des demandes vérifie les permissions R4/R5 et interdit d'attribuer R5 directement lors d'une approbation.
- Ces garde-fous ne fournissent pas encore un départ volontaire ni une expulsion. Ne pas simuler ces opérations par des DELETE/UPDATE directs depuis Android.
- **À FAIRE :** migration ciblée avec RPC SECURITY DEFINER et verrouillage cohérent de l'alliance ; dernier R5 ne peut pas partir/être expulsé sans transfert préalable ; R4 ne peut expulser que les rangs autorisés ; R5 peut gérer les membres selon la règle produit ; nettoyage ou conservation explicite des demandes/invitations/notifications ; appels Android et confirmations UI. Définir les règles de rétention des messages et historiques avant toute suppression.
- **Statut :** ABSENT / À CONCEVOIR. Aucun changement de schéma ni donnée Supabase dans ce lot.

## Lot 69 — FCM : fenêtre de course d'appartenance (P5.5/P5.7)
**AUDITÉ — CONTRÔLE SERVEUR PRÉSENT MAIS NON ATOMIQUE AVEC L'ENVOI EXTERNE.**
- `send-alliance-push/index.ts` authentifie le JWT, vérifie que le message appartient à l'auteur, exige que l'auteur soit R4/R5, filtre les destinataires par appartenance active, puis récupère leurs jetons FCM.
- Le contrôle d'appartenance des destinataires est une lecture séparée de la lecture des jetons ; le départ d'un membre après ce contrôle mais avant l'appel FCM reste possible. L'envoi vers FCM est externe et ne peut pas être rendu atomique avec une transaction Postgres couvrant l'ensemble de la requête HTTP.
- Le payload lie chaque notification à `recipient_user_id`, et le client Android peut rejeter une notification d'un ancien compte ; cela protège contre un changement de compte local, mais ne garantit pas à lui seul l'appartenance actuelle à l'alliance.
- **Amélioration raisonnable :** rapprocher au maximum le contrôle membership du moment d'envoi, réduire les données de destinataires en attente, et surtout traiter la notification persistée comme source d'autorité : à l'ouverture/lecture de l'inbox, vérifier l'appartenance actuelle côté serveur/RLS. Si une garantie stricte de non-livraison après départ est requise, ne pas promettre cette garantie avec FCM ; le push doit rester un simple signal sans contenu confidentiel et l'accès au contenu doit être contrôlé côté serveur.
- **À FAIRE :** vérifier les politiques RLS de lecture des notifications et les appels Android de récupération ; tests de départ avant émission, pendant batch et après réception ; vérifier le déploiement Edge Function et le secret Firebase séparément. Aucun déploiement ni secret consulté/modifié.
- Aucun changement de code ou de données dans ce lot.

## Bilan et limites
- **FAIT :** correction documentaire du faux positif Lot 60 après lecture de l'appelant ; approfondissement des RPC R5 et de la fenêtre FCM.
- **À FAIRE :** tests d'intégration de l'adoption complète ; concevoir RPC leave/remove ; vérifier RLS/inbox et la confidentialité du payload push.
- **NON EXÉCUTÉ :** tests, build, APK, Actions, transfert appareil, déploiement Edge.
- **NON MODIFIÉ :** données joueurs, comptes, sauvegardes, secrets, schéma Supabase et branches historiques.
- Lots K (tests finaux) et N (APK final) restent réservés.
