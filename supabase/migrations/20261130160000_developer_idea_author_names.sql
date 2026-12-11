-- Expose only in-game display names to authenticated developers reviewing suggestions.
-- Regular players cannot call this RPC or enumerate other players' profiles.
create or replace function private.fetch_app_improvement_author_names(p_user_ids uuid[])
returns table(user_id uuid, player_name text)
language plpgsql
stable
security definer
set search_path = ''
as $$
begin
    if auth.uid() is null or not private.is_app_developer() then
        raise exception 'Developer access required';
    end if;
    if coalesce(cardinality(p_user_ids), 0) > 100 then
        raise exception 'Too many player IDs requested';
    end if;

    return query
    select p.user_id, left(nullif(trim(p.player_name), ''), 80)
    from public.player_profiles p
    where p.user_id = any(coalesce(p_user_ids, '{}'::uuid[]));
end;
$$;

create or replace function public.fetch_app_improvement_author_names(p_user_ids uuid[])
returns table(user_id uuid, player_name text)
language sql
stable
security invoker
set search_path = ''
as $$
    select * from private.fetch_app_improvement_author_names(p_user_ids);
$$;

revoke all on function public.fetch_app_improvement_author_names(uuid[]) from public, anon;
grant execute on function public.fetch_app_improvement_author_names(uuid[]) to authenticated;
revoke all on function private.fetch_app_improvement_author_names(uuid[]) from public, anon, authenticated;
grant execute on function private.fetch_app_improvement_author_names(uuid[]) to authenticated;
