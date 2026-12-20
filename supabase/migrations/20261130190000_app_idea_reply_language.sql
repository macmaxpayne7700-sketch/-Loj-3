-- Store the developer's reply language separately from the author's idea language.
alter table public.app_improvement_requests
    add column if not exists developer_reply_language text not null default 'fr'
    check (developer_reply_language in ('fr','it','ru','en','de','tr','zh-CN','ja','ko'));

drop function if exists public.review_app_improvement(uuid,text,text);
drop function if exists private.review_app_improvement(uuid,text,text);

create function private.review_app_improvement(
    p_request_id uuid,
    p_status text,
    p_developer_reply text,
    p_reply_language text default 'fr'
) returns boolean
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_language text := coalesce(nullif(trim(p_reply_language), ''), 'fr');
begin
    if auth.uid() is null or not private.is_app_developer() then
        raise exception 'Developer access required';
    end if;
    if p_status not in ('accepted','rejected','needs_info','in_progress','implemented') then
        raise exception 'Statut invalide.';
    end if;
    if char_length(coalesce(p_developer_reply, '')) > 3000 then
        raise exception 'La réponse est trop longue.';
    end if;
    if v_language not in ('fr','it','ru','en','de','tr','zh-CN','ja','ko') then
        raise exception 'Langue de réponse invalide.';
    end if;

    update public.app_improvement_requests
    set status = p_status,
        developer_reply = trim(coalesce(p_developer_reply, '')),
        developer_reply_language = v_language,
        reviewed_by = auth.uid(),
        reviewed_at = now(),
        updated_at = now()
    where id = p_request_id;

    if not found then
        raise exception 'Proposition introuvable.';
    end if;
    return true;
end;
$$;

create function public.review_app_improvement(
    p_request_id uuid,
    p_status text,
    p_developer_reply text,
    p_reply_language text default 'fr'
) returns boolean
language sql
security invoker
set search_path = ''
as $$
    select private.review_app_improvement(p_request_id, p_status, p_developer_reply, p_reply_language);
$$;

revoke all on function public.review_app_improvement(uuid,text,text,text) from public, anon;
grant execute on function public.review_app_improvement(uuid,text,text,text) to authenticated;
revoke all on function private.review_app_improvement(uuid,text,text,text) from public, anon, authenticated;
grant execute on function private.review_app_improvement(uuid,text,text,text) to authenticated;
