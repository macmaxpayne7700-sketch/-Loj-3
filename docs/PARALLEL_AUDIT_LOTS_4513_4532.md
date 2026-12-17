# Groupe 4513–4532 — réconciliation Supabase et prérequis du fencing

Date de l'audit : 2026-12-17  
Branche : `android/rebuild-from-main`  
Projet Supabase contrôlé : `land-of-jail-assistant` (`cegtwxvidiiqgyfqzdix`)

## Résultat

Audit en lecture seule. Aucune migration appliquée, aucune donnée modifiée, aucun test ni build lancé.

### Dérive de l'historique des migrations

Comparaison de l'arbre Git `supabase/migrations/` avec `supabase_migrations.schema_migrations` sur le projet actif :

- 30 fichiers de migration dans la branche.
- 38 versions enregistrées dans Supabase.
- 12 versions ont exactement le même identifiant et le même nom.
- 26 versions Supabase n'ont pas de fichier local portant le même identifiant.
- 18 fichiers locaux n'ont pas leur version dans l'historique Supabase.

Versions enregistrées sur Supabase mais absentes du dépôt sous le même identifiant :

| Version | Nom enregistré |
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
| 20261123193943 | secure_app_improvement_rpcs |
| 20261123195246 | alliance_join_requests_hardened |
| 20261123195543 | developer_r5_alliance_privileges |
| 20261123202556 | alliance_member_rank_management |
| 20261123202712 | grant_authenticated_rank_rpc |
| 20261123202752 | secure_alliance_rank_management |
| 20261123202828 | fix_rank_manager_membership_guard |
| 20261130171736 | developer_only_app_improvement_deletion |
| 20261130171756 | developer_idea_author_names |
| 20261130171758 | private_app_improvement_attachments |
| 20261130171759 | app_idea_source_language |
| 20261130171800 | app_idea_reply_language |
| 20261130183752 | app_idea_reply_history |
| 20261204155649 | secure_officer_messages_and_member_inbox |
| 20261209090443 | alliance_push_tokens |
| 20261213121927 | private_player_profile_backup_storage |
| 20261214084959 | grant_notification_read_at_update |

Fichiers locaux absents de l'historique Supabase sous le même identifiant :

| Version locale | Nom |
|---|---|
| 20261123194000 | secure_app_improvement_rpcs |
| 20261123194500 | alliance_join_requests_hardened |
| 20261123201500 | developer_r5_alliance_privileges |
| 20261123212500 | alliance_member_rank_management |
| 20261123213000 | grant_authenticated_rank_rpc |
| 20261123214000 | secure_alliance_rank_management |
| 20261123215000 | fix_rank_manager_membership_guard |
| 20261130150000 | developer_only_app_improvement_deletion |
| 20261130160000 | developer_idea_author_names |
| 20261130170000 | private_app_improvement_attachments |
| 20261130180000 | app_idea_source_language |
| 20261130190000 | app_idea_reply_language |
| 20261130200000 | app_idea_reply_history |
| 20261204090600 | secure_officer_messages_and_member_inbox |
| 20261208110000 | alliance_push_tokens |
| 20261213120000 | private_player_profile_backup_storage |
| 20261214094700 | grant_notification_read_at_update |
| 20261214123000 | cancel_own_pending_alliance_join_request |

Les écarts montrent notamment que plusieurs changements semblent avoir été appliqués avec des identifiants temporels différents de ceux des fichiers actuellement versionnés. Cela ne prouve pas que le SQL est différent ou identique : il faut retrouver les sources originales et comparer les définitions effectives avant toute réparation.

## Contrôle de sécurité du fencing

Le schéma live de `public.game_account_profiles` demeure celui déjà relevé :

- clé primaire : `(user_id, profile_id)` ;
- RLS activée ;
- politiques SELECT / INSERT / UPDATE / DELETE limitées au propriétaire ;
- droits SQL CRUD accordés au rôle `authenticated` ;
- accès USAGE au schéma `private` pour `authenticated`.

Conséquence : RLS protège l'accès entre utilisateurs, mais les clients authentifiés disposent encore des droits directs d'écriture sur leurs propres lignes. Le futur fencing devra donc migrer tous les écrivains vers les RPC avant de retirer les droits REST directs. La migration ne doit pas être déployée en plusieurs morceaux.

## Décision technique

Aucun fichier SQL de fencing n'a été ajouté dans ce groupe. La dérive d'historique est un blocage préalable : ajouter une migration avec un identifiant arbitraire ou reconstruire les migrations manquantes à partir de leur nom pourrait fausser l'état de référence du CLI Supabase.

Ordre de résolution recommandé :

1. retrouver les sources historiques exactes des migrations absentes (anciens commits, branches, sauvegardes ou journaux de déploiement) ;
2. comparer leur SQL aux définitions live et aux fichiers locaux actuels ;
3. établir une table de correspondance version/nom/contenu, sans réécrire l'historique de production à l'aveugle ;
4. définir une stratégie de réparation compatible avec Supabase CLI et valider le plan sur un environnement non productif ;
5. seulement ensuite préparer la migration atomique `restore_epoch` + RPC de réservation et d'écriture ;
6. migrer les chemins Android automatique, manuel, restauration individuelle, restauration par lot et import ZIP ;
7. retirer les droits directs d'écriture uniquement lorsque tous les clients ont basculé et que les tests SQL/Android couvrent les chemins.

## Périmètre et vérifications

- Lectures : arborescence Git, liste Supabase des migrations, `supabase_migrations.schema_migrations`, fonctions et droits de sécurité.
- Aucun contenu de profil utilisateur n'a été lu.
- Aucune DDL/DML, migration, modification RLS ou modification de données n'a été exécutée.
- Aucun test, lint, compilation, build, APK ou GitHub Actions n'a été lancé conformément à la consigne de campagne globale différée.

## Suite

Le prochain groupe doit retrouver les sources historiques des versions divergentes et vérifier les différences réelles de SQL, avant de toucher à la migration de fencing.
