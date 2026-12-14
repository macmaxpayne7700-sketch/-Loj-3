# Lots 180–184 — demandes Alliance et contrôle des accès

Branche : android/rebuild-from-main. Audit statique ciblé et portage limité. Aucun test, build, workflow Actions ou APK exécuté.

## Lot 180 — annulation d'une demande d'adhésion
- FAIT / CODE ÉCRIT : ajout de cancelMyAllianceJoinRequest dans SupabaseAuthRepository, avec validation UUID et allowlist RPC explicite.
- FAIT / UI ÉCRITE : bouton « Annuler ma demande » visible uniquement pour les demandes dont le statut local est pending ; la liste est rechargée après la réponse serveur.
- FAIT / MIGRATION ÉCRITE, NON APPLIQUÉE : 20261214123000_cancel_own_pending_alliance_join_request.sql. Fonction SECURITY DEFINER à search_path vide, vérifie auth.uid(), verrouille la ligne FOR UPDATE, refuse les statuts déjà traités et ne supprime que la demande de l'utilisateur connecté. Les droits directs INSERT/UPDATE/DELETE sur la table restent inchangés ; l'action passe uniquement par le RPC.
- GARDE-FOU DE CONCURRENCE : l'approbation/rejet existant verrouille également la demande. Si l'officier obtient le verrou en premier, l'annulation renvoie false après examen du statut ; si l'annulation passe en premier, la demande n'existe plus lorsque l'officier la relit. Aucun statut approuvé ne peut être retiré par ce RPC.
- À VALIDER : tests SQL concurrents, test RPC authentifié, test UI et application de migration après revue du schéma distant.

## Lot 181 — permissions de retrait
- FAIT / GARDE-FOU ÉCRIT : l'identité du demandeur est déterminée exclusivement par auth.uid() ; aucun identifiant utilisateur fourni par Android ne peut désigner une autre personne.
- À FAIRE : tests avec utilisateur non connecté, demande d'un autre compte, UUID inconnu, demande déjà approuvée/refusée et double clic concurrent.
- NON EXÉCUTÉ : aucune requête Supabase distante et aucun test SQL.

## Lot 182 — cohérence du flux d'adhésion
- FAIT / CONFIRMÉ PAR AUDIT : l'application lit les demandes personnelles par compte et n'accorde pas le rang effectif au demandeur ; la décision R4/R5 reste serveur.
- À FAIRE : vérifier sur base de test l'ordre entre création, approbation, rafraîchissement des adhésions et liaison locale, notamment si l'approbation survient pendant que l'écran est ouvert.
- DÉCISION : ne pas modifier la logique d'attribution des rangs ni la table des adhésions dans ce lot.

## Lot 183 — historique et notifications
- FAIT / DÉCISION : l'annulation supprime uniquement la ligne de demande encore en attente ; elle ne touche ni l'adhésion, ni le profil joueur, ni les captures, ni les notifications, ni les jetons FCM.
- RISQUE À CONFIRMER : cette suppression ne conserve pas un état historique « annulée ». Le schéma actuel n'autorise que pending/approved/rejected ; introduire un quatrième statut demanderait une migration distincte et une décision sur la rétention. Aucun historique n'est supprimé par ce RPC au-delà de la demande ciblée elle-même.
- À FAIRE : décider si un historique des demandes annulées est nécessaire et définir la durée de conservation avant toute évolution.

## Lot 184 — départ d'une alliance et exclusion cloud
- AUDITÉ NON MODIFIÉ : aucun RPC/API Android transactionnel de départ volontaire ou d'exclusion cloud n'est ajouté ici ; le retrait du roster local reste distinct d'une sortie de l'alliance côté serveur.
- À FAIRE / BLOQUANTS MÉTIER : règles d'autorisation R4/R5, protection du dernier R5 et transfert préalable, invitations/demandes en attente, comportement des notifications historiques, concurrence avec approbation/transfert de rang et réconciliation du profil local après départ.
- DÉCISION : ne pas créer de DELETE REST Android ni de fonction d'exclusion avant d'avoir défini et testé ces règles.

## Fichiers et commits
- SupabaseAuthRepository.kt — 06cff5d
- AllianceScreenRestored.kt — 6bb0a7a
- Migration 20261214123000_cancel_own_pending_alliance_join_request.sql — 5c7255f

## Bilan
- ÉCRIT NON EXÉCUTÉ : annulation d'une demande pending, côté Android et migration SQL locale au dépôt.
- AUDITÉ NON MODIFIÉ : autorisations globales, départ volontaire, exclusion cloud et historique des demandes.
- BLOQUÉ AVANT VALIDATION : migration non appliquée, tests non exécutés, aucune validation appareil.
- AUCUNE ACTION DESTRUCTIVE DISTANTE : aucun membre, compte, profil, archive, capture, notification ou jeton supprimé/modifié ; aucune donnée Supabase distante touchée.
- main et les branches historiques restent inchangées. Aucun workflow Actions lancé.
