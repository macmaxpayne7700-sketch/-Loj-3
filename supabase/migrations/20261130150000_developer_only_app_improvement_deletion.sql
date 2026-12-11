-- Only an authenticated application developer may permanently delete an idea.
-- No end-user delete path is exposed.
create or replace function private.delete_app_improvement(p_request_id uuid)
returns boolean
language plpgsql
security definer
set search_path = ''
as $$
begin
    if auth.uid() is null or not private.is_app_developer() then
        raise exception 'Developer access required';
    end if;

    delete from public.app_improvement_requests
    where id = p_request_id;

    if not found then
        raise exception 'Proposition introuvable.';
    end if;

    return true;
end;
$$;

create or replace function public.delete_app_improvement(p_request_id uuid)
returns boolean
language sql
security invoker
set search_path = ''
as $$
    select private.delete_app_improvement(p_request_id);
$$;

revoke all on function public.delete_app_improvement(uuid) from public, anon;
grant execute on function public.delete_app_improvement(uuid) to authenticated;
revoke all on function private.delete_app_improvement(uuid) from public, anon, authenticated;
grant execute on function private.delete_app_improvement(uuid) to authenticated;
