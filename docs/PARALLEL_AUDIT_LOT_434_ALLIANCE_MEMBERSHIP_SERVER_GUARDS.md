# Lot 434 — audit réel des garde-fous d'adhésion Alliance

Date : 2026-12-14  
Branche : `android/rebuild-from-main`  
Projet Supabase : `cegtwxvidiiqgyfqzdix`

## Vérifications en lecture seule

Schéma live :
- `alliance_members` possède une unicité sur `(alliance_id, user_id)`, pas sur `user_id` seul.
- Aucun doublon actuel de `user_id` n'a été retourné par le contrôle live.
- Les RPC présentes sont `accept_alliance_invite`, `submit_alliance_join_request`, `review_alliance_join_request` et `cancel_my_alliance_join_request`.
- Aucun RPC `leave_alliance` ou `remove_alliance_member` n'est présent.

Fonctions live :
- `accept_alliance_invite` verrouille l'invitation, mais ne vérifie pas les adhésions existantes de l'utilisateur. Une réacceptation peut incrémenter `uses` une seconde fois ; une autre invitation peut créer une seconde adhésion.
- `submit_alliance_join_request` ne vérifie que l'appartenance à l'alliance demandée, pas l'appartenance à une autre alliance.
- `review_alliance_join_request` verrouille la demande, mais ne sérialise pas les approbations concurrentes d'un même utilisateur entre plusieurs demandes et ne vérifie pas les autres adhésions.
- `cancel_my_alliance_join_request` et `review_alliance_join_request` verrouillent la même ligne de demande : leur course annulation/approbation est donc sérialisée.

La fonction Edge `send-alliance-push` vérifie l'adhésion active avant l'envoi et ne met pas le contenu du message dans le push. Une course demeure entre la vérification d'adhésion et la livraison FCM ; le contenu reste protégé par la boîte de réception et l'identité du destinataire.

## Travaux serveur encore nécessaires

1. Sérialiser les opérations d'adhésion par utilisateur dans acceptation, soumission et approbation.
2. Ajouter une contrainte unique globale sur `alliance_members(user_id)` après recontrôle de l'absence de doublons juste avant migration.
3. Rendre l'acceptation d'une invitation idempotente pour un membre déjà dans la même alliance, sans consommer un usage supplémentaire ; refuser une autre alliance.
4. Refuser une demande ou une approbation si l'utilisateur appartient déjà à une autre alliance.
5. Concevoir et tester `leave_alliance` et `remove_alliance_member`, avec transfert R5 obligatoire avant départ du propriétaire et sans toucher au profil joueur.

## Décision de sécurité

Aucune modification de schéma ni de donnée live n'a été exécutée dans ce lot. L'historique des migrations local/live est déjà divergent ; une migration ne doit pas être appliquée tant que son nom/source locale et son ordre ne sont pas réconciliés. Le contrôle sans doublon effectué aujourd'hui ne remplace pas le contrôle transactionnel lors de l'application.

## Validation

Audit SQL strictement en lecture seule. Pas de tests de concurrence multi-session, pas de migration, pas de déploiement Edge Function, pas de build/APK.
