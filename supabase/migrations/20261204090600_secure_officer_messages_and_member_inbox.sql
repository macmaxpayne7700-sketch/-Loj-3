-- Separate private officer announcements from durable member inbox notifications.
-- Only the RPC below may fan out a message; recipient identities are derived server-side.

drop policy if exists "Alliance members and developers can read messages" on public.alliance_messages;
drop policy if exists "Alliance officers and developers can read messages" on public.alliance_messages;

create policy "Alliance officers and developers can read messages"
  on public.alliance_messages
  for select
  to authenticated
  using (
    private.is_app_developer()
    or exists (
      select 1
      from public.alliance_members m
      where m.alliance_id = alliance_messages.alliance_id
        and m.user_id = (select auth.uid())
        and m.game_rank in ('R4', 'R5')
    )
  );

create table if not exists public.alliance_member_notifications (
  id uuid primary key default gen_random_uuid(),
  alliance_id uuid not null references public.alliances(id) on delete cascade,
  recipient_user_id uuid not null references auth.users(id) on delete cascade,
  source_message_id uuid references public.alliance_messages(id) on delete set null,
  title text not null check (char_length(btrim(title)) between 1 and 120),
  body text not null check (char_length(btrim(body)) between 1 and 2000),
  category text not null check (category in ('general', 'event', 'war', 'rules', 'recruitment')),
  author_user_id uuid not null references auth.users(id) on delete restrict,
  author_name text not null,
  created_at timestamptz not null default now(),
  read_at timestamptz,
  constraint alliance_member_notifications_source_recipient_key
    unique (source_message_id, recipient_user_id)
);

create index if not exists alliance_member_notifications_recipient_created_idx
  on public.alliance_member_notifications (recipient_user_id, created_at desc);

create index if not exists alliance_member_notifications_alliance_idx
  on public.alliance_member_notifications (alliance_id, created_at desc);

alter table public.alliance_member_notifications enable row level security;

revoke all on public.alliance_member_notifications from anon, authenticated;
grant select on public.alliance_member_notifications to authenticated;
grant update (read_at) on public.alliance_member_notifications to authenticated;

drop policy if exists "Members read their own alliance notifications" on public.alliance_member_notifications;
create policy "Members read their own alliance notifications"
  on public.alliance_member_notifications
  for select
  to authenticated
  using (
    recipient_user_id = (select auth.uid())
    and exists (
      select 1
      from public.alliance_members m
      where m.alliance_id = alliance_member_notifications.alliance_id
        and m.user_id = (select auth.uid())
    )
  );

drop policy if exists "Members mark their own alliance notifications read" on public.alliance_member_notifications;
create policy "Members mark their own alliance notifications read"
  on public.alliance_member_notifications
  for update
  to authenticated
  using (
    recipient_user_id = (select auth.uid())
    and exists (
      select 1
      from public.alliance_members m
      where m.alliance_id = alliance_member_notifications.alliance_id
        and m.user_id = (select auth.uid())
    )
  )
  with check (
    recipient_user_id = (select auth.uid())
    and exists (
      select 1
      from public.alliance_members m
      where m.alliance_id = alliance_member_notifications.alliance_id
        and m.user_id = (select auth.uid())
    )
  );

create or replace function private.post_alliance_announcement(
  p_alliance_id uuid,
  p_title text,
  p_body text,
  p_category text,
  p_is_pinned boolean default false,
  p_send_to_all boolean default false
) returns uuid
language plpgsql
security definer
set search_path to ''
as $function$
declare
  v_rank text;
  v_message_id uuid;
  v_title text := btrim(coalesce(p_title, ''));
  v_body text := btrim(coalesce(p_body, ''));
  v_category text := lower(btrim(coalesce(p_category, 'general')));
  v_author_name text;
begin
  if auth.uid() is null then raise exception 'Authentication required'; end if;
  if p_alliance_id is null
     or char_length(v_title) not between 1 and 120
     or char_length(v_body) not between 1 and 2000
     or v_category not in ('general', 'event', 'war', 'rules', 'recruitment') then
    raise exception 'Invalid alliance announcement';
  end if;

  select m.game_rank into v_rank
  from public.alliance_members m
  where m.alliance_id = p_alliance_id and m.user_id = auth.uid();

  if coalesce(v_rank, '') not in ('R4', 'R5') then
    raise exception 'Only R4 and R5 members can publish alliance announcements';
  end if;
  if coalesce(p_is_pinned, false) and v_rank <> 'R5' and not private.is_app_developer() then
    raise exception 'Only the current R5 can pin an alliance announcement';
  end if;

  select coalesce(nullif(p.player_name, ''), 'Membre')
    into v_author_name
  from public.player_profiles p
  where p.user_id = auth.uid();

  insert into public.alliance_messages(
    alliance_id, author_user_id, author_name, title, body, category, is_pinned, pinned_at
  )
  values (
    p_alliance_id, auth.uid(), coalesce(v_author_name, 'Membre'),
    v_title, v_body, v_category, coalesce(p_is_pinned, false),
    case when coalesce(p_is_pinned, false) then now() else null end
  )
  returning id into v_message_id;

  if coalesce(p_send_to_all, false) then
    insert into public.alliance_member_notifications(
      alliance_id, recipient_user_id, source_message_id,
      title, body, category, author_user_id, author_name, created_at
    )
    select
      p_alliance_id, m.user_id, v_message_id,
      v_title, v_body, v_category, auth.uid(),
      coalesce(v_author_name, 'Membre'), now()
    from public.alliance_members m
    where m.alliance_id = p_alliance_id
    on conflict (source_message_id, recipient_user_id) do nothing;
  end if;

  return v_message_id;
end;
$function$;

-- Preserve compatibility with already-installed Android builds using the 5-argument RPC.
create or replace function public.post_alliance_announcement(
  p_alliance_id uuid,
  p_title text,
  p_body text,
  p_category text,
  p_is_pinned boolean default false
) returns uuid
language sql
security invoker
set search_path to ''
as $function$
  select private.post_alliance_announcement(
    p_alliance_id, p_title, p_body, p_category, p_is_pinned, false
  );
$function$;

create or replace function public.post_alliance_announcement(
  p_alliance_id uuid,
  p_title text,
  p_body text,
  p_category text,
  p_is_pinned boolean,
  p_send_to_all boolean
) returns uuid
language sql
security invoker
set search_path to ''
as $function$
  select private.post_alliance_announcement(
    p_alliance_id, p_title, p_body, p_category, p_is_pinned, p_send_to_all
  );
$function$;

revoke all on function private.post_alliance_announcement(uuid, text, text, text, boolean, boolean)
  from public, anon, authenticated;
revoke all on function public.post_alliance_announcement(uuid, text, text, text, boolean, boolean)
  from public, anon;
grant execute on function private.post_alliance_announcement(uuid, text, text, text, boolean, boolean)
  to authenticated;
grant execute on function public.post_alliance_announcement(uuid, text, text, text, boolean, boolean)
  to authenticated;

-- The existing 5-argument wrapper remains callable for older app builds, but cannot broadcast.
