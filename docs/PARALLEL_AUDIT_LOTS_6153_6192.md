# Audit parallèle 6153–6192 — concurrence des validations d'adhésion

## Périmètre inspecté
- `supabase/migrations/20261123194500_alliance_join_requests_hardened.sql`
- `supabase/migrations/20261123201500_developer_r5_alliance_privileges.sql`
- `supabase/migrations/20261123212500_alliance_member_rank_management.sql`
- `supabase/migrations/20261123214000_secure_alliance_rank_management.sql`
- `supabase/migrations/20261123215000_fix_rank_manager_membership_guard.sql`
- `supabase/migrations/20261214123000_cancel_own_pending_alliance_join_request.sql`
- méthodes Android `reviewAllianceJoinRequest`, `submitAllianceJoinRequest`, `cancelMyAllianceJoinRequest`.

## Défaut confirmé : autorisation de revue non sérialisée avec les changements de rang

Dans `private.review_alliance_join_request`, la transaction verrouille la demande avec `SELECT ... FOR UPDATE`, puis vérifie `private.can_manage_alliance(v_req.alliance_id)`. Elle ne verrouille pas la ligne correspondante de `public.alliances` avant la vérification d'autorisation.

À l'inverse, les opérations de gestion de rang et de transfert R5 verrouillent la ligne de l'alliance avec `PERFORM 1 FROM public.alliances WHERE id = ... FOR UPDATE` avant de vérifier le rang du demandeur et de le modifier.

Il existe donc une course possible :
1. un R4 lance l'approbation et verrouille la demande ;
2. sa fonction lit son rang R4 via `can_manage_alliance` ;
3. une opération concurrente peut modifier son rang après sa vérification, car la revue ne détient pas le verrou de l'alliance ;
4. la revue peut poursuivre l'insertion du membre et l'approbation après la perte du rang qui autorisait cette action.

La vérification de rôle n'est donc pas atomique par rapport aux changements de rôle. Même si la transaction d'approbation est cohérente en elle-même, son autorisation peut devenir obsolète avant le commit.

## Correctif recommandé
Dans une migration additive, modifier `private.review_alliance_join_request` pour verrouiller la ligne de `public.alliances` associée à la demande avant l'appel à `private.can_manage_alliance`, puis vérifier que l'alliance existe. Cela sérialise la revue avec les opérations de rang/transfert qui utilisent déjà ce verrou :
- si la revue obtient le verrou en premier, elle termine avec l'autorisation valide au point de sérialisation ;
- si le changement de rang obtient le verrou en premier, la revue attend puis évalue le rang après le commit du changement.

Conserver le verrou de la demande et les contrôles existants. Ajouter des tests de concurrence SQL couvrant les deux ordres d'acquisition du verrou et les changements R4/R5 pendant une revue.

## Pourquoi aucun patch SQL n'est appliqué dans ce lot
L'historique des migrations Supabase live et les migrations versionnées dans le dépôt ont déjà un drift documenté. Modifier une ancienne migration ou appliquer une nouvelle migration sans réconciliation du baseline risquerait de créer une divergence supplémentaire. Le défaut est documenté pour une correction additive après réconciliation. Aucun SQL n'a été exécuté et aucune donnée de production n'a été modifiée.

## Autres contrôles
- La fonction d'annulation verrouille la demande puis supprime uniquement une demande appartenant à `auth.uid()` et encore `pending`; la revue et l'annulation sont ainsi sérialisées sur la même ligne de demande.
- Le dépôt Android valide les UUID et rangs avant RPC et ne traite pas la réponse de revue comme un rang local faisant autorité.
- Les contrôles R5 et le rôle de développeur R4 restent appliqués côté serveur dans les fonctions de gestion des rangs.
- Les tests existants ont été lus, pas exécutés.

## Statut
- Rapport seul, aucun correctif de code ou migration ajouté.
- Aucun test, lint, compilation, build, APK ou GitHub Actions lancé.
- Aucune opération Supabase / production.
- Dépôt de travail : `macmaxpayne7700-sketch/-Loj-3`, branche `android/rebuild-from-main`.
- Dépôt GitHub 1 non modifié.
