-- Allow a player to withdraw only their own pending alliance join request.
-- The row lock serializes cancellation against officer approval/rejection.
create or replace function private.cancel_my_alliance_join_request(
  p_request_id uuid
) returns boolean
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_request public.alliance_join_requests%rowtype;
  v_deleted integer;
begin
  if auth.uid() is null then
    raise exception 'Authentication required';
  end if;

  select * into v_request
  from public.alliance_join_requests
  where id = p_request_id
    and user_id = auth.uid()
  for update;

  if not found or v_request.status <> 'pending' then
    return false;
  end if;

  delete from public.alliance_join_requests
  where id = p_request_id
    and user_id = auth.uid()
    and status = 'pending';

  get diagnostics v_deleted = row_count;
  return v_deleted = 1;
end;
$$;

create or replace function public.cancel_my_alliance_join_request(
  p_request_id uuid
) returns boolean
language sql
set search_path = ''
as $$
  select private.cancel_my_alliance_join_request(p_request_id);
$$;

revoke all on function private.cancel_my_alliance_join_request(uuid) from public, anon, authenticated;
grant execute on function private.cancel_my_alliance_join_request(uuid) to authenticated;
revoke all on function public.cancel_my_alliance_join_request(uuid) from public, anon;
grant execute on function public.cancel_my_alliance_join_request(uuid) to authenticated;
