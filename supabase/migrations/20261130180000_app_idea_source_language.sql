-- Preserve the language selected by the author for every idea.
-- The original title, description and developer reply remain unchanged in storage.
alter table public.app_improvement_requests
    add column if not exists source_language text not null default 'fr'
    check (source_language in ('fr','it','ru','en','de','tr','zh-CN','ja','ko'));

-- Replace the six-argument RPC instead of overloading it: PostgREST must not
-- have two equally applicable signatures when callers omit default arguments.
drop function if exists public.submit_app_improvement(text,text,text,text,text,text[]);
drop function if exists private.submit_app_improvement(text,text,text,text,text,text[]);

create function private.submit_app_improvement(
    p_title text,
    p_description text,
    p_category text default 'other',
    p_ai_summary text default '',
    p_ai_category text default 'other',
    p_ai_questions text[] default '{}',
    p_source_language text default 'fr'
) returns uuid
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_id uuid;
    v_language text := coalesce(nullif(trim(p_source_language), ''), 'fr');
begin
    if auth.uid() is null then
        raise exception 'Authentication required';
    end if;
    if char_length(trim(coalesce(p_title, ''))) not between 5 and 120 then
        raise exception 'Le titre doit contenir entre 5 et 120 caractères.';
    end if;
    if char_length(trim(coalesce(p_description, ''))) not between 15 and 4000 then
        raise exception 'La description doit contenir entre 15 et 4000 caractères.';
    end if;
    if p_category not in ('bug','idea','game_data','interface','performance','other') then
        raise exception 'Catégorie invalide.';
    end if;
    if p_ai_category not in ('bug','idea','game_data','interface','performance','other') then
        p_ai_category := 'other';
    end if;
    if v_language not in ('fr','it','ru','en','de','tr','zh-CN','ja','ko') then
        raise exception 'Langue source invalide.';
    end if;
    if (select count(*) from public.app_improvement_requests
        where user_id = auth.uid() and created_at > now() - interval '1 hour') >= 5 then
        raise exception 'Limite atteinte : maximum 5 propositions par heure.';
    end if;

    insert into public.app_improvement_requests(
        user_id, title, description, category, ai_summary, ai_category, ai_questions, source_language
    )
    values (
        auth.uid(), trim(p_title), trim(p_description), p_category,
        left(coalesce(p_ai_summary, ''), 1200), p_ai_category,
        (coalesce(p_ai_questions, '{}'))[1:5], v_language
    )
    returning id into v_id;

    return v_id;
end;
$$;

create function public.submit_app_improvement(
    p_title text,
    p_description text,
    p_category text default 'other',
    p_ai_summary text default '',
    p_ai_category text default 'other',
    p_ai_questions text[] default '{}',
    p_source_language text default 'fr'
) returns uuid
language sql
security invoker
set search_path = ''
as $$
    select private.submit_app_improvement(
        p_title, p_description, p_category, p_ai_summary, p_ai_category, p_ai_questions, p_source_language
    );
$$;

revoke all on function public.submit_app_improvement(text,text,text,text,text,text[],text) from public, anon;
grant execute on function public.submit_app_improvement(text,text,text,text,text,text[],text) to authenticated;
revoke all on function private.submit_app_improvement(text,text,text,text,text,text[],text) from public, anon, authenticated;
grant execute on function private.submit_app_improvement(text,text,text,text,text,text[],text) to authenticated;
