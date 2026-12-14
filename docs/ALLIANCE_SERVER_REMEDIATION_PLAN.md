# Alliance server remediation plan — live status and remaining work

Date: 2026-12-14  
Target branch: `android/rebuild-from-main`  
Supabase project: `cegtwxvidiiqgyfqzdix`

**Authorization:** the user explicitly authorized scoped Supabase modifications on 2026-12-14. The private developer allow-list RLS hardening and three missing FK indexes have since been applied and verified. Other server changes remain pending review; do not infer authorization to delete player data, accounts, backups, or secrets.

This document is maintained as an audit/status record. Always compare against the live database before applying SQL.

## 1. Enforce one active alliance membership per account

### Observed
- **À REVALIDER** `alliance_members` previously showed uniqueness on `(alliance_id, user_id)`, not on `user_id` alone. Recheck live constraints before any change.
- `accept_alliance_invite` does not reject a user who already belongs to a different alliance.
- `submit_alliance_join_request` rejects an existing membership in the requested alliance, but does not reject membership in another alliance.
- `review_alliance_join_request` inserts the approved membership without checking for membership in another alliance.
- Android now reads the signed-in user's memberships and hides create/join actions when one already exists. This is a UX guard, not a server security guarantee.

### Proposed correction
1. Audit and resolve any existing duplicate memberships before adding a global unique constraint.
2. Enforce the one-membership rule transactionally in invite acceptance, join-request submission and join-request approval.
3. Make accepting an invite for the same existing alliance idempotent without consuming another invite use.
4. Serialize competing invite/request approvals for the same user so concurrent requests cannot create two memberships.
5. Add a unique constraint/index on `alliance_members(user_id)` only after duplicate cleanup and confirmation that one-alliance-per-account is the intended product rule.

## 2. Add safe leave and member-removal workflows

No server RPC for voluntary leave or R4/R5 member removal was found.

### Proposed correction
- `leave_alliance`: a member may leave; an R5 must transfer leadership first. The alliance owner cannot leave while still owner.
- `remove_alliance_member`: authorize R5 (and the documented developer exception); optionally R4 only if explicitly desired. Prevent removing the current R5/owner without a transfer.
- Preserve the player's account/profile data; remove only the membership association and write an auditable event.
- Return a clear result to Android so the roster, linked alliance ID and notifications can be refreshed safely.

## 3. Harden the developer allow-list table

### Observed
- **RESOLVED 2026-12-14:** RLS is enabled on `private.app_developers`; all table privileges are revoked from `public`, `anon` and `authenticated`. Verified `relrowsecurity=true` and no direct SELECT/INSERT rights for anon/authenticated.
- `private.is_app_developer()` remains SECURITY DEFINER, owned by postgres, with an empty search_path. Session-level tests for a real developer and an ordinary player are still pending.
- Remaining Supabase security advisor warning: leaked-password protection is disabled. It must be enabled in the Supabase Auth dashboard; no supported Auth-settings write tool was available in this workflow.

### Proposed correction
- Recheck table owner, function owner and `FORCE ROW LEVEL SECURITY` behavior.
- Enable RLS with no client-facing policies if the security-definer owner path remains valid.
- Revoke any unnecessary direct grants and keep developer membership changes service-role/admin-only.
- Re-test the public boolean developer-check RPC for ordinary users and developers.

## 4. Restore reproducible migration history

### Observed
- **Audit 2026-12-14:** live Supabase migration history contains 37 applied versions; target branch contains 28 local migration files.
- Eight remote migrations are absent locally by migration name: `initial_alliance_platform_for_105_members`, `fix_rls_policy_recursion_and_permissions`, `enable_creator_membership_and_authenticated_access`, `harden_private_authorization_functions`, `index_alliance_data_and_optimize_rls`, `rank_based_alliance_profile_visibility`, `restrict_game_account_profiles_to_authenticated_users`, `alliance_join_requests`.
- Seventeen matching migration names have a timestamp/version mismatch. `alliance_join_requests_hardened` appears twice remotely but only once locally.
- Do not run global `supabase db push` until the complete history is reconciled. Preserve remote applied versions; retrieve exact source migrations from reliable Git history or a database baseline.

### Proposed correction
- Reconcile the full remote migration history against both GitHub repositories and the target branch.
- Restore the missing bootstrap source or create an explicitly documented baseline/squash strategy.
- Preserve already-applied remote versions; do not replay old migrations blindly.
- Confirm a clean project can be built from the documented baseline plus subsequent migrations before any deployment.

## 5. Required regression scenarios

- Existing member cannot join a second alliance through invite, request or approval.
- Same-alliance invite recovery is idempotent and does not consume another use.
- Concurrent invite acceptance and request approval cannot create duplicate memberships.
- R1–R4 leave rules; R5 transfer-before-leave; R4/R5 removal authorization.
- Removed/left members stop receiving new alliance pushes.
- RLS denies direct access to developer allow-list while the developer-check RPC remains correct.
- Fresh-project migration replay matches the already-applied project schema and policies.

## Other verified Supabase changes

- **Applied 2026-12-14:** three indexes on `alliance_member_notifications(author_user_id)`, `alliance_messages(author_user_id)`, and `app_improvement_replies(author_id)`. They are new and currently unused; do not remove until workload is observed.
- **Still pending:** session-level RLS/developer RPC tests; one-active-alliance enforcement and safe leave/removal RPC design; FCM Edge Function deployment after Firebase secret verification; migration-history reconciliation.
- **FCM race:** membership eligibility is checked before token retrieval/send, but the check and FCM delivery are not transactional. A member can leave between those operations.

## Safety boundary

The 2026-12-14 authorization permits scoped schema/security work. It does not authorize destructive player-data cleanup, account deletion, backup deletion, or secret rotation/removal without separate explicit confirmation. No global migration push until history reconciliation is complete.
