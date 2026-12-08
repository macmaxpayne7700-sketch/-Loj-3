-- Store one FCM registration per authenticated user and app installation.
-- The token is private device-routing data and is never readable by other members.

create table if not exists public.alliance_push_tokens (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null default auth.uid() references auth.users(id) on delete cascade,
  device_id text not null check (char_length(btrim(device_id)) between 1 and 128),
  fcm_token text not null check (char_length(btrim(fcm_token)) between 20 and 4096),
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  constraint alliance_push_tokens_user_device_key unique (user_id, device_id)
);

create index if not exists alliance_push_tokens_user_idx
  on public.alliance_push_tokens (user_id);

alter table public.alliance_push_tokens enable row level security;

revoke all on public.alliance_push_tokens from anon, authenticated;
grant select, insert, update, delete on public.alliance_push_tokens to authenticated;

drop policy if exists "Users read their own push tokens" on public.alliance_push_tokens;
create policy "Users read their own push tokens"
  on public.alliance_push_tokens for select to authenticated
  using (user_id = (select auth.uid()));

drop policy if exists "Users register their own push tokens" on public.alliance_push_tokens;
create policy "Users register their own push tokens"
  on public.alliance_push_tokens for insert to authenticated
  with check (user_id = (select auth.uid()));

drop policy if exists "Users update their own push tokens" on public.alliance_push_tokens;
create policy "Users update their own push tokens"
  on public.alliance_push_tokens for update to authenticated
  using (user_id = (select auth.uid()))
  with check (user_id = (select auth.uid()));

drop policy if exists "Users remove their own push tokens" on public.alliance_push_tokens;
create policy "Users remove their own push tokens"
  on public.alliance_push_tokens for delete to authenticated
  using (user_id = (select auth.uid()));
