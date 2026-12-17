# Audit lots 4553–4572 — provenance des migrations Supabase et vérification des fonctions actives

Date : 2026-12-17  
Branche : `android/rebuild-from-main`

## Objectif

Poursuivre la récupération des migrations absentes du dépôt mais présentes dans l'historique Supabase, en examinant l'historique Git, les chemins supprimés/rebaptisés et les effets encore visibles dans la base active. Aucun changement de schéma ni de données n'est effectué.

## 1. Recherche de provenance Git

Les neuf enregistrements live sans fichier source exact identifiés au lot précédent ont été recherchés par chemin dans l'historique des deux branches examinées :

- `audit/ameliorations-android`
- `android/rebuild-from-main`

Pour les neuf chemins de migration attendus, l'API GitHub ne retourne aucun commit associé à ce chemin dans ces branches. La recherche de code GitHub par nom complet et par nom de migration ne retourne aucun fichier indexé.

Le parcours paginé de l'historique de `audit/ameliorations-android` confirme que cette branche contient une longue suite de commits applicatifs, mais ne permet pas de retrouver les neuf scripts absents. Les 24 migrations historiques déjà récupérées restent identiques octet pour octet entre les deux branches ; cela ne constitue pas une preuve du contenu SQL des neuf migrations manquantes.

### Migrations live toujours sans source retrouvée

| Version live | Nom |
|---|---|
| 20261122190543 | initial_alliance_platform_for_105_members |
| 20261122190555 | fix_rls_policy_recursion_and_permissions |
| 20261122190602 | enable_creator_membership_and_authenticated_access |
| 20261122190635 | harden_private_authorization_functions |
| 20261122190658 | index_alliance_data_and_optimize_rls |
| 20261122191010 | rank_based_alliance_profile_visibility |
| 20261123125231 | restrict_game_account_profiles_to_authenticated_users |
| 20261123191829 | alliance_join_requests |
| 20261123192231 | alliance_join_requests_hardened |

Le second enregistrement live `alliance_join_requests_hardened` (`20261123195246`) a un candidat local de même nom déjà identifié au lot 4533–4552 ; cela ne résout pas l'enregistrement antérieur `20261123192231`.

**Conclusion de provenance :** aucune source SQL originale supplémentaire n'a pu être récupérée depuis les branches et chemins accessibles examinés. Il serait dangereux de recréer ces fichiers à partir de leurs seuls noms ou de l'état courant de la base : les effets actuels ne permettent pas de reconstituer avec certitude le contenu, l'ordre ni les intentions exactes des migrations historiques.

## 2. Contrôle en lecture seule des fonctions d'alliance en production

Une inspection des définitions et privilèges des fonctions PostgreSQL existantes a été faite sans lire de données de membres et sans exécuter de fonction métier.

Constats utiles :

- Plusieurs fonctions privées d'alliance sont en `SECURITY DEFINER` avec `search_path = ''`, propriétaire `postgres`, et qualifient explicitement leurs objets ; ce modèle est cohérent avec le durcissement attendu.
- Les wrappers publics `accept_alliance_invite`, `create_alliance_as_r5`, `submit_alliance_join_request` et `review_alliance_join_request` sont des wrappers `SECURITY INVOKER` avec `search_path = ''` et EXECUTE accordé à `authenticated`.
- Trois anciennes fonctions publiques `can_manage_alliance`, `is_alliance_member` et `is_alliance_owner` apparaissent encore comme `SECURITY DEFINER` avec `search_path = 'public'`. La vérification des ACL indique qu'elles ne sont exécutables ni par `anon`, ni par `authenticated` dans l'état observé. Elles ne doivent pas être considérées comme des interfaces RPC accessibles aux clients.
- Les fonctions privées correspondantes utilisent le modèle plus strict `search_path = ''`. Il faut conserver cette distinction lors de toute future remise en cohérence des migrations.

Ces observations ne démontrent pas à elles seules que les migrations manquantes sont responsables de ces objets, ni que leurs définitions actuelles correspondent exactement au SQL appliqué historiquement. Elles fournissent un état de référence pour une future migration de réconciliation.

## 3. Décision de sécurité

Aucun script SQL n'a été reconstitué, copié, renuméroté ou appliqué. Aucun droit, aucune politique RLS, aucune fonction et aucune donnée n'ont été modifiés.

La réconciliation des migrations reste bloquante avant toute nouvelle migration de fencing cloud : il faut obtenir les sources historiques authentiques (export SQL, sauvegarde de migration, ancien dépôt ou artefact CI) ou préparer une procédure de baseline/reconciliation explicitement vérifiée, sans prétendre que des scripts reconstruits sont les originaux.

## 4. Vérifications et limites

- Historique Git interrogé pour les neuf chemins sur les deux branches.
- Recherche de code GitHub par noms exacts : aucun résultat.
- Définitions PostgreSQL et privilèges des fonctions d'alliance consultés en lecture seule.
- Aucun test, lint, compilation, build, APK ou GitHub Actions lancé, conformément à la consigne d'attendre la fin de tous les lots.
- Aucune migration live appliquée ; aucune donnée modifiée.

## Résultat

Lot 4553–4572 : audit de provenance et contrôle SQL en lecture seule terminé. Aucun correctif applicatif publié ; rapport uniquement.
