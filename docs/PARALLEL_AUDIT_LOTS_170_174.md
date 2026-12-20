# Lots 170–174 — cycle de vie des adhésions Alliance et conservation des données

Branche : `android/rebuild-from-main`
Méthode : audit statique croisé Android, RPC Supabase et migrations SQL. Aucun test, build, workflow Actions ou appel RPC de mutation exécuté.

## Lot 170 — retrait du roster local versus retrait cloud
- **FAIT / CONFIRMÉ** : `AllianceScreenRestored.kt` propose « Retirer du roster local » et appelle uniquement `persist(workspace.members.filterNot ...)`. Cette action ne supprime aucune ligne de `alliance_members`.
- **FAIT / CONFIRMÉ** : le dépôt Android possède des RPC pour créer une alliance, accepter une invitation, demander/revoir une adhésion, transférer R5 et modifier les rangs, mais aucune méthode `leaveAlliance` ou `removeAllianceMember`.
- **RISQUE UX** : le libellé local peut être interprété comme un retrait réel de l'alliance. Il doit rester explicitement « roster local » et être distinct d'une future action cloud.
- **À FAIRE** : ajouter des actions cloud séparées, avec confirmation, état réseau et rechargement serveur après succès.

## Lot 171 — adhésions multiples et alliance liée à l'application
- **FAIT / CONFIRMÉ** : `fetchMyAllianceMemberships()` récupère toutes les lignes `alliance_members` du compte, et l'écran les affiche ; lorsqu'il y en a plusieurs, il indique qu'une seule peut être liée dans l'espace local à la fois.
- **FAIT / CONFIRMÉ** : le lien local `linkedAllianceId` est une sélection d'affichage/synchronisation ; les permissions restent calculées à partir du rang serveur vérifié pour l'alliance sélectionnée.
- **À FAIRE** : tester les cas 0/1/plusieurs adhésions, compte A→B, changement d'alliance liée et échec réseau. Ne jamais utiliser le rang stocké dans le profil local pour autoriser une opération cloud.
- **NON DÉCIDÉ** : ne pas imposer maintenant une contrainte SQL globale « un seul membership par utilisateur » : les données et le parcours existants tolèrent plusieurs adhésions. Toute règle de cardinalité nécessite une décision produit et une migration dédiée.

## Lot 172 — demandes d'adhésion en attente
- **FAIT / CONFIRMÉ** : l'index partiel `alliance_join_requests_one_pending_per_user` empêche deux demandes en attente pour le même couple alliance/utilisateur, mais autorise des demandes vers des alliances différentes.
- **FAIT / CONFIRMÉ** : la demande est créée/modifiée par RPC ; le joueur peut lire ses demandes et les officiers autorisés peuvent les examiner. L'approbation insère l'adhésion puis marque la demande comme approuvée dans la même fonction SQL.
- **ÉCART / À FAIRE** : aucun parcours Android ni RPC de retrait/annulation d'une demande en attente n'a été trouvé dans les méthodes autorisées du dépôt. Prévoir une annulation limitée au demandeur et au statut pending, transactionnelle et testée contre une approbation concurrente.
- **À TESTER** : demande réémise, approbation/rejet simultané, compte qui change pendant le rafraîchissement, et demandes historiques après changement d'alliance.

## Lot 173 — départ volontaire et exclusion par un officier
- **ÉCART CONFIRMÉ / NON IMPLÉMENTÉ** : aucun RPC SQL de départ volontaire ou d'exclusion d'un membre n'a été trouvé dans les migrations d'alliance examinées ; aucune méthode Android correspondante n'existe.
- **À FAIRE** : deux RPC distinctes et transactionnelles. Départ : utilisateur authentifié = membre concerné ; si R5, transfert de direction préalable obligatoire. Exclusion : demandeur R5 (ou développeur autorisé dans les conditions déjà appliquées au rang), cible membre de cette alliance, interdiction de s'exclure soi-même et d'exclure le R5 courant.
- **GARDE-FOU OBLIGATOIRE** : verrouiller la ligne `alliances` avant les contrôles/modifications, revérifier demandeur et cible dans la transaction, empêcher une alliance sans R5 et retourner un résultat explicite si l'état a changé.
- **À TESTER** : deux exclusions concurrentes, départ contre transfert R5, départ pendant l'approbation d'une demande, cible déjà partie, et tentative d'exclure le dernier R5.

## Lot 174 — conservation des données, notifications et jetons
- **FAIT / CONFIRMÉ** : `alliance_push_tokens` est rattaché à `user_id` et `device_id`, pas à une alliance. Le jeton représente une installation/compte.
- **FAIT / CONFIRMÉ** : `alliance_member_notifications` est lié à l'alliance et au destinataire ; la lecture exige encore une adhésion active. Les notifications ne doivent pas être supprimées au seul motif qu'un membre quitte l'alliance.
- **GARDE-FOU** : un départ/exclusion ne doit pas supprimer le compte, le profil joueur, les sauvegardes ZIP/cloud, les captures, la progression, les jetons FCM ou les notifications historiques. Il doit uniquement retirer l'adhésion concernée et, si nécessaire, invalider le lien d'alliance local.
- **À FAIRE** : définir l'accès historique aux notifications après départ (masquer via RLS ou conserver un accès historique explicite) avant de coder le retrait ; ne pas modifier la politique RLS par intuition.
- **BLOQUÉ** : aucun déploiement Supabase ni aucune migration n'a été exécuté dans ce lot.

## Bilan
- **FAIT / AUDITÉ** : différence entre roster local et membership serveur ; gestion des adhésions multiples ; unicité limitée des demandes en attente ; nature compte/appareil des jetons FCM.
- **ÉCARTS À FAIRE** : annulation d'une demande, départ volontaire, exclusion par R5, tests de concurrence et décision sur l'accès historique aux notifications.
- **AUDITÉ NON MODIFIÉ** : aucune source applicative ni migration SQL modifiée dans ces lots.
- **NON EXÉCUTÉ** : tests, compilation, Actions, APK, RPC de mutation et migration Supabase.
- Aucune adhésion, demande, notification, donnée de joueur, sauvegarde, capture, session ou jeton n'a été modifié/supprimé.
