-- Enforce one cloud alliance membership per authenticated player.
-- Existing membership data is checked before the unique index is created.
do $$
begin
  if exists (
    select 1
    from public.alliance_members
    group by user_id
    having count(*) > 1
  ) then
    raise exception 'Cannot enforce one alliance per user: duplicate memberships require manual review';
  end if;
end;
$$;

create unique index if not exists alliance_members_one_alliance_per_user_idx
  on public.alliance_members(user_id);

-- Serialize membership-entry paths per authenticated user. The unique index
-- remains the final database-level guard against any unanticipated writer.
create or replace function private.submit_alliance_join_request(
  p_server_number text, p_alliance_tag text, p_player_name text, p_requested_rank text
) returns uuid
language plpgsql security definer set search_path = ''
as $$
declare
  v_alliance_id uuid;
  v_matches integer;
  v_request_id uuid;
begin
  if auth.uid() is null then raise exception 'Authentication required'; end if;
  if length(trim(p_server_number)) not between 1 and 6 or trim(p_server_number) !~ '^[0-9]+$' then raise exception 'Invalid server number'; end if;
  if length(trim(p_alliance_tag)) not between 1 and 12 then raise exception 'Alliance tag must contain 1 to 12 characters'; end if;
  if length(trim(p_player_name)) not between 1 and 40 then raise exception 'Player name must contain 1 to 40 characters'; end if;
  if p_requested_rank not in ('R1','R2','R3','R4','R5') then raise exception 'Invalid requested rank'; end if;

  perform pg_catalog.pg_advisory_xact_lock(
    pg_catalog.hashtext('alliance-membership'),
    pg_catalog.hashtext(auth.uid()::text)
  );

  if exists (select 1 from public.alliance_members m where m.user_id=auth.uid()) then
    raise exception 'You already belong to a cloud alliance';
  end if;

  select count(*), (array_agg(id))[1] into v_matches, v_alliance_id
  from public.alliances
  where server_number = trim(p_server_number)
    and upper(regexp_replace(alliance_name, '[^[:alnum:]]', '', 'g')) =
        upper(regexp_replace(trim(p_alliance_tag), '[^[:alnum:]]', '', 'g'));
  if v_matches = 0 then raise exception 'Alliance not found on this server. Check server and tag.'; end if;
  if v_matches > 1 then raise exception 'Several alliances match this tag. Ask an R5 for an invitation code.'; end if;

  insert into public.alliance_join_requests(alliance_id,user_id,player_name,requested_rank)
  values(v_alliance_id,auth.uid(),trim(p_player_name),p_requested_rank)
  on conflict (alliance_id,user_id) where status='pending'
  do update set player_name=excluded.player_name, requested_rank=excluded.requested_rank, created_at=now()
  returning id into v_request_id;
  return v_request_id;
end;
$$;

create or replace function private.review_alliance_join_request(
  p_request_id uuid, p_approve boolean, p_approved_rank text default 'R1'
) returns boolean
language plpgsql security definer set search_path = ''
as $$
declare
  v_req public.alliance_join_requests%rowtype;
  v_owner boolean;
  v_existing_alliance_id uuid;
begin
  if auth.uid() is null then raise exception 'Authentication required'; end if;
  select * into v_req from public.alliance_join_requests where id=p_request_id for update;
  if not found then raise exception 'Join request not found'; end if;
  if v_req.status <> 'pending' then raise exception 'Join request already reviewed'; end if;
  if not private.can_manage_alliance(v_req.alliance_id) then raise exception 'Only R4/R5 can review requests'; end if;

  if p_approve then
    perform pg_catalog.pg_advisory_xact_lock(
      pg_catalog.hashtext('alliance-membership'),
      pg_catalog.hashtext(v_req.user_id::text)
    );

    select m.alliance_id into v_existing_alliance_id
    from public.alliance_members m
    where m.user_id = v_req.user_id
    limit 1;

    if v_existing_alliance_id is not null and v_existing_alliance_id <> v_req.alliance_id then
      raise exception 'This player already belongs to another cloud alliance';
    end if;

    select exists(select 1 from public.alliances a where a.id=v_req.alliance_id and a.created_by=auth.uid()) into v_owner;
    if p_approved_rank not in ('R1','R2','R3','R4','R5') then
      raise exception 'Invalid approved rank';
    end if;
    if p_approved_rank='R5' and not v_owner then
      raise exception 'Only alliance owner can assign R5';
    end if;
    insert into public.alliance_members(alliance_id,user_id,game_rank)
    values(v_req.alliance_id,v_req.user_id,p_approved_rank)
    on conflict (alliance_id,user_id) do nothing;
    update public.alliance_join_requests set status='approved', reviewed_by=auth.uid(), reviewed_at=now() where id=p_request_id;
  else
    update public.alliance_join_requests set status='rejected', reviewed_by=auth.uid(), reviewed_at=now() where id=p_request_id;
  end if;
  return true;
end;
$$;

create or replace function private.accept_alliance_invite(p_token text)
returns uuid
language plpgsql security definer set search_path = ''
as $$
declare
  v_invite public.alliance_invites%rowtype;
  v_existing_alliance_id uuid;
begin
  if auth.uid() is null then raise exception 'Authentication required'; end if;

  select * into v_invite
  from public.alliance_invites
  where token_hash = pg_catalog.encode(extensions.digest(p_token, 'sha256'), 'hex')
    and expires_at > now() and uses < max_uses
  for update;
  if not found then raise exception 'Invalid or expired invitation'; end if;

  perform pg_catalog.pg_advisory_xact_lock(
    pg_catalog.hashtext('alliance-membership'),
    pg_catalog.hashtext(auth.uid()::text)
  );

  select m.alliance_id into v_existing_alliance_id
  from public.alliance_members m
  where m.user_id = auth.uid()
  limit 1;

  if v_existing_alliance_id is not null then
    if v_existing_alliance_id = v_invite.alliance_id then
      return v_invite.alliance_id;
    end if;
    raise exception 'You already belong to another cloud alliance';
  end if;

  insert into public.alliance_members(alliance_id, user_id, game_rank)
  values (v_invite.alliance_id, auth.uid(), 'R1');

  update public.alliance_invites set uses = uses + 1 where id = v_invite.id;
  return v_invite.alliance_id;
end;
$$;
