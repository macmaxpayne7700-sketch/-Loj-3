# Alliance server remediation plan — preparation only

Date: 2026-12-12  
Target branch: `android/rebuild-from-main`  
Status: **proposal only — no SQL/DDL has been executed or added to Supabase**

This plan records the server-side gaps found while restoring the Android Alliance workspace. It deliberately does not change the live schema.

## 1. Enforce one active alliance membership per account

### Observed
- `alliance_members` currently has uniqueness on `(alliance_id, user_id)`, not on `user_id` alone.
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
- `private.app_developers` has RLS disabled.
- Effective privilege checks did not show direct table SELECT/INSERT/UPDATE/DELETE rights for `anon` or `authenticated`; the developer-check function is security-definer.
- This remains a defense-in-depth finding; no change was applied.

### Proposed correction
- Recheck table owner, function owner and `FORCE ROW LEVEL SECURITY` behavior.
- Enable RLS with no client-facing policies if the security-definer owner path remains valid.
- Revoke any unnecessary direct grants and keep developer membership changes service-role/admin-only.
- Re-test the public boolean developer-check RPC for ordinary users and developers.

## 4. Restore reproducible migration history

### Observed
- The live project reports 34 applied migrations; the target branch tracks 25 migration files.
- Six initial Alliance/bootstrap migrations are absent from the target branch, including table creation, initial RLS/authorization and rank-based profile visibility.
- Invitation RPCs exist in the live database, but their defining source migration is not tracked in the target branch.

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

## Approval boundary

Until the user explicitly authorizes Supabase schema work, keep this as a plan only. No live migrations, table changes, policy changes, data cleanup or function replacement are permitted.
