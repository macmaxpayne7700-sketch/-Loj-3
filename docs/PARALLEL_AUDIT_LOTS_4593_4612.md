# Audit lots 4593–4612 — administration des alliances

Date : 2026-12-17  
Branche : `android/rebuild-from-main`  
Périmètre : départ, exclusion, transfert R5, changements de rang, création/révocation d'invitations, suppression d'alliance.

## Résumé

Audit en lecture seule du schéma Supabase actif, des fonctions SQL exposées et du dépôt Android. Aucune modification du code ni de la base n'a été effectuée.

Constats principaux :
- Le transfert R5 et le changement de rang sont centralisés dans des RPC sécurisées et sérialisés par verrouillage de la ligne `alliances`. Aucun défaut de concurrence évident n'a été trouvé dans ces deux fonctions lors de cette lecture.
- Il n'existe actuellement aucune RPC serveur de départ volontaire, d'exclusion d'un membre, de révocation d'invitation ou de suppression d'alliance.
- Les politiques RLS ne proposent pas de chemin DELETE pour les tables d'adhésion, d'invitation ou d'alliance. Les permissions SQL larges affichées dans `information_schema` ne suffisent donc pas à contourner RLS.
- En revanche, les politiques autorisent encore la création directe d'une alliance et la modification directe de ses métadonnées par son propriétaire. Cela permet de contourner les validations et le verrouillage de la RPC officielle de création.

## 1. Transfert R5 et changements de rang

Les fonctions actives sont :
- `private.transfer_alliance_r5(uuid, uuid)`, exposée par `public.transfer_alliance_r5` ;
- `private.set_alliance_member_rank(uuid, uuid, text)`, exposée par `public.set_alliance_member_rank`.

Les deux fonctions :
- exigent une session authentifiée ;
- verrouillent la ligne de l'alliance avec `SELECT ... FOR UPDATE` ;
- vérifient le rôle de l'appelant ;
- vérifient que le destinataire est déjà R4 ;
- rétrogradent l'ancien R5 avant de promouvoir le nouveau ;
- mettent à jour `alliances.created_by` dans la même transaction.

Le verrou commun sérialise ces opérations pour une alliance donnée. Le transfert direct du R5 courant vers un autre R4 est donc atomique dans le flux RPC examiné. Le changement de rang interdit également à un utilisateur de modifier son propre rang et interdit de rétrograder directement le R5 courant.

Limite restante : aucune contrainte SQL ne garantit à elle seule qu'une alliance possède exactement un R5. L'invariant dépend donc toujours des RPC et de l'absence de chemins d'écriture directs alternatifs. Ajouter une contrainte ou un mécanisme différé devra tenir compte des transferts transactionnels.

## 2. Départ, exclusion et suppression

L'inventaire des fonctions publiques/privées liées aux alliances ne contient aucune fonction de type :
- `leave_alliance` ;
- `remove_alliance_member` / exclusion ;
- `delete_alliance` ;
- `revoke_alliance_invite`.

Aucune méthode Android correspondante n'a été trouvée dans `SupabaseAuthRepository.kt`. Le dépôt expose bien la création et l'acceptation d'invitations, les demandes d'adhésion, les changements de rang et le transfert R5.

Les tables `alliance_members`, `alliance_invites` et `alliances` n'ont pas de politique RLS DELETE. Le départ volontaire, l'exclusion, la révocation et la suppression ne sont donc pas simplement des fonctions oubliées côté Android : il manque aussi les opérations serveur autorisées qui préserveraient les invariants.

Conséquence produit : un membre ne dispose pas d'un parcours serveur de départ ; un R4/R5 ne dispose pas d'un parcours serveur d'exclusion ; le R5 ne peut pas supprimer proprement l'alliance via les droits actuellement observés. Il faudra définir explicitement le cas du dernier R5, le transfert préalable obligatoire, et le traitement des demandes/invitations/messages associés.

## 3. Défaut confirmé : création directe contournant la RPC

La politique RLS `authenticated users create alliance as owner` autorise un INSERT dans `alliances` dès lors que `created_by = auth.uid()`. Elle ne réapplique pas les validations de `private.create_alliance_as_r5` (format du serveur, normalisation du tag, vérification de l'appartenance préalable, verrou consultatif).

La politique `alliance creator joins as R5` permet ensuite à ce même utilisateur d'insérer sa propre adhésion en R5 si `private.is_alliance_owner(alliance_id)` est vraie.

Ainsi, un client authentifié peut créer directement une ligne d'alliance puis son adhésion R5, sans passer par la RPC officielle. Le contrôle unique existant porte sur la paire exacte `(server_number, alliance_name)` ; il ne remplace pas le verrou et la normalisation du tag utilisés par la RPC. Des tags équivalents après normalisation peuvent donc échapper à la règle métier.

La politique `owner updates alliance` autorise aussi le propriétaire à modifier les métadonnées de son alliance tant que `created_by` reste son propre identifiant. Un changement direct de serveur ou de tag peut donc contourner les validations et le verrou de création. Le contrôle RLS empêche toutefois de transférer directement `created_by` à un autre compte.

**Correction coordonnée à prévoir :** supprimer le chemin d'INSERT direct pour `alliances` et `alliance_members` après vérification des usages clients, puis faire passer création et modifications de métadonnées par des RPC transactionnelles. Ne pas révoquer ces droits avant que toutes les versions clientes prises en charge utilisent le nouveau flux.

## 4. Invitations

La RPC `create_alliance_invite` vérifie le rôle R4/R5, borne `max_uses` à 105 et génère un secret aléatoire dont seul le hash est stocké.

La politique RLS autorise néanmoins aussi l'INSERT direct d'une invitation si `created_by = auth.uid()` et si l'appelant peut gérer l'alliance. Les politiques ne donnent pas de chemin UPDATE/DELETE direct. Il faudra donc centraliser aussi la création et ajouter une RPC de révocation qui vérifie le rôle et l'alliance, plutôt que d'ouvrir un DELETE générique.

L'acceptation et la consommation d'invitation conservent les défauts de cohérence déjà documentés dans le groupe 4573–4592 ; ils ne sont pas corrigés dans ce lot.

## 5. RLS et privilèges observés

RLS est activé sur `alliances`, `alliance_members`, `alliance_invites` et `alliance_join_requests`. FORCE RLS n'est pas activé.

Les privilèges SQL accordés à `anon` et `authenticated` sont larges sur certaines de ces tables, mais les politiques RLS observées ne fournissent pas de politique anon et ne fournissent pas de DELETE pour les tables d'administration. Il ne faut donc pas conclure à un accès effectif simplement à partir de `information_schema.table_privileges`.

Politiques importantes :
- `alliances` : INSERT propriétaire, SELECT membre/propriétaire, UPDATE propriétaire ;
- `alliance_members` : INSERT créateur en R5, SELECT membres ;
- `alliance_invites` : INSERT R4/R5, SELECT R4/R5 ;
- `alliance_join_requests` : SELECT demandeur ou gestionnaire.

## 6. Plan de correction — sans application en production

1. Réconcilier d'abord l'historique de migrations Supabase et les sources SQL manquantes déjà documentés dans les groupes 4493–4552.
2. Fermer les chemins directs de création/édition qui contournent les RPC, après inventaire de compatibilité des versions clientes.
3. Ajouter des RPC transactionnelles de départ, exclusion, révocation d'invitation et suppression d'alliance.
4. Définir les règles de succession : aucun départ/exclusion du R5 tant qu'un nouveau R5 n'est pas promu ; empêcher la suppression d'une alliance avec un état de leadership incohérent.
5. Conserver un verrou commun par alliance pour toutes les mutations de membres/rangs ; ajouter les contraintes SQL compatibles avec le modèle réel.
6. Ajouter des tests SQL de permissions et de concurrence, puis des tests Android des parcours et erreurs.
7. Réduire les grants directs seulement après migration de tous les appels clients.

## 7. État d'exécution

- SQL : lecture seule ; aucune donnée modifiée.
- Migrations : aucune créée ou appliquée.
- Android : aucun fichier modifié.
- Tests, lint, compilation, build, APK et GitHub Actions : non lancés, conformément à la consigne d'attendre la fin des audits.
- Le rapport est un audit de l'état Supabase observé le 17 décembre 2026 ; les résultats devront être revalidés avant toute migration.

