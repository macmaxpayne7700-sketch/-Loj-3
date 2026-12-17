# Groupe 4533–4552 — récupération des sources historiques de migrations

Date : 2026-12-17  
Branche de travail : `android/rebuild-from-main`  
Branche historique retrouvée : `audit/ameliorations-android`  
Projet Supabase : `land-of-jail-assistant` (`cegtwxvidiiqgyfqzdix`)

## Découverte principale

La branche historique `audit/ameliorations-android` (HEAD `113413b3bf7b0d28054d599211a7cfd87caa142a`, commit du 2026-12-09) contient 24 fichiers SQL de migration.

Les 24 fichiers existent aussi dans `android/rebuild-from-main`. Comparaison des SHA Git des blobs : **24/24 identiques octet pour octet** entre les deux branches. Cela fournit une source historique confirmée pour ces fichiers ; ce n'est pas une reconstruction basée sur les noms.

Les autres branches visibles ont aussi été inspectées :
- `main` : seulement la migration initiale de profils de compte dans son arbre ;
- `audit/amelioraciones-android` : aucun fichier de migration ;
- `fix/gemini-quota-handling` : aucun fichier de migration ;
- `android/rebuild-from-main` : 30 fichiers de migration ;
- `audit/ameliorations-android` : 24 fichiers historiques.

## Correspondance des 24 fichiers historiques avec Supabase

Les neuf lignes marquées « identique » ont le même identifiant de migration dans le dépôt et dans l'historique live. Pour les quinze autres, le fichier SQL source existe, mais son identifiant temporel local diffère de la version enregistrée sur Supabase.

| Nom de migration | Version du fichier | Version Supabase | État |
|---|---:|---:|---|
| alliance_r5_registration_and_transfer | 20261123192933 | 20261123192933 | identique |
| alliance_r5_transfer_current_rank | 20261123193130 | 20261123193130 | identique |
| app_improvement_requests | 20261123193748 | 20261123193748 | identique |
| secure_app_improvement_rpcs | 20261123194000 | 20261123193943 | version divergente |
| alliance_join_requests_hardened | 20261123194500 | 20261123195246 | version divergente |
| developer_r5_alliance_privileges | 20261123201500 | 20261123195543 | version divergente |
| alliance_member_rank_management | 20261123212500 | 20261123202556 | version divergente |
| grant_authenticated_rank_rpc | 20261123213000 | 20261123202712 | version divergente |
| secure_alliance_rank_management | 20261123214000 | 20261123202752 | version divergente |
| fix_rank_manager_membership_guard | 20261123215000 | 20261123202828 | version divergente |
| alliance_officer_messages | 20261126160338 | 20261126160338 | identique |
| alliance_member_profile_verifications | 20261127202023 | 20261127202023 | identique |
| alliance_profile_verification_fk_indexes | 20261127202052 | 20261127202052 | identique |
| deny_direct_profile_verification_access | 20261127202121 | 20261127202121 | identique |
| alliance_important_message_metadata | 20261128110618 | 20261128110618 | identique |
| secure_alliance_message_pinning | 20261128110722 | 20261128110722 | identique |
| developer_only_app_improvement_deletion | 20261130150000 | 20261130171736 | version divergente |
| developer_idea_author_names | 20261130160000 | 20261130171756 | version divergente |
| private_app_improvement_attachments | 20261130170000 | 20261130171758 | version divergente |
| app_idea_source_language | 20261130180000 | 20261130171759 | version divergente |
| app_idea_reply_language | 20261130190000 | 20261130171800 | version divergente |
| app_idea_reply_history | 20261130200000 | 20261130183752 | version divergente |
| secure_officer_messages_and_member_inbox | 20261204090600 | 20261204155649 | version divergente |
| alliance_push_tokens | 20261208110000 | 20261209090443 | version divergente |

Deux autres migrations locales ont une correspondance de nom en production, mais des identifiants divergents :

| Nom | Version du fichier | Version Supabase |
|---|---:|---:|
| private_player_profile_backup_storage | 20261213120000 | 20261213121927 |
| grant_notification_read_at_update | 20261214094700 | 20261214084959 |

Bilan sur les 30 fichiers actuels :
- 12 versions locales ont un identifiant présent tel quel dans l'historique live ;
- 17 fichiers ont une migration live de même nom mais un identifiant différent ;
- 1 fichier, `cancel_own_pending_alliance_join_request`, n'a pas de version enregistrée sur le projet live.

## Entrées live toujours sans source SQL correspondante retrouvée

Après rapprochement par nom, huit noms uniques restent sans fichier source dans les cinq branches inspectées, représentant neuf entrées d'historique (car `alliance_join_requests_hardened` apparaît deux fois côté Supabase) :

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

La version live `20261123195246_alliance_join_requests_hardened` a bien une source locale par nom, à la version `20261123194500`. En revanche, la ligne plus ancienne `20261123192231` reste sans source et son rôle exact doit être éclairci.

## Interprétation et décision

La dérive n'est pas uniforme :
- certaines migrations ont le bon identifiant et le bon nom ;
- dix-sept sources SQL connues correspondent au nom live, mais pas à son identifiant ;
- neuf lignes live n'ont pas de source SQL retrouvée ;
- une migration locale n'est pas enregistrée en production.

La comparaison de nom ne prouve pas que le SQL réellement appliqué est identique au fichier local. Les SHA Git prouvent seulement que les deux branches Git contiennent le même fichier. Il faut encore comparer les effets SQL observables et, si disponibles, retrouver les journaux ou artefacts de déploiement.

**Aucun fichier de migration n'a été renommé, copié, réécrit ou appliqué.** Il ne faut surtout pas renuméroter les 17 fichiers divergents pour les faire correspondre artificiellement à la production, ni modifier la table d'historique Supabase à la main.

Étapes suivantes :
1. examiner les commits historiques qui ont introduit les fichiers et leurs changements de nom/version ;
2. vérifier les définitions SQL live pour chaque migration divergente, en commençant par celles qui touchent à la sécurité/RLS ;
3. retrouver les neuf sources manquantes via l'historique plus ancien, les sauvegardes ou les journaux de déploiement ;
4. construire un plan de réparation testé sur une base de préproduction ;
5. reprendre seulement ensuite le fencing `restore_epoch` et les RPC atomiques.

## Vérifications et périmètre

- 5 branches accessibles inspectées pour les arbres de migrations.
- 24 SHA de blobs comparés entre les branches historique et de travail : tous identiques.
- 38 migrations live et 30 fichiers locaux rapprochés.
- Aucune lecture de contenu de profil utilisateur.
- Aucun SQL DDL/DML, aucune modification RLS, aucune migration appliquée.
- Aucun test, lint, compilation, build, APK ou GitHub Actions lancé, conformément à la campagne globale différée.
