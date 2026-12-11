-- Preserve every distinct non-empty developer reply instead of retaining only the latest one.
create table if not exists public.app_improvement_replies (
    id uuid primary key default gen_random_uuid(),
    request_id uuid not null references public.app_improvement_requests(id) on delete cascade,
    author_id uuid not null references auth.users(id) on delete restrict,
    reply_text text not null check (char_length(reply_text) between 1 and 3000),
    reply_language text not null check (reply_language in ('fr','it','ru','en','de','tr','zh-CN','ja','ko')),
    created_at timestamptz not null default now()
);

create index if not exists app_improvement_replies_request_created_idx
    on public.app_improvement_replies(request_id, created_at asc);

-- Multiple replies may legitimately share the same transaction timestamp.
alter table public.app_improvement_replies enable row level security;

drop policy if exists "Authors and developers can read idea replies" on public.app_improvement_replies;
create policy "Authors and developers can read idea replies"
    on public.app_improvement_replies
    for select
    to authenticated
    using (
        exists (
            select 1
            from public.app_improvement_requests r
            where r.id = request_id
              and (r.user_id = (select auth.uid()) or private.is_app_developer())
        )
    );

revoke all on table public.app_improvement_replies from anon, authenticated;
grant select on table public.app_improvement_replies to authenticated;

-- Seed the currently stored reply so existing conversations are not lost.
insert into public.app_improvement_replies (
    request_id, author_id, reply_text, reply_language, created_at
)
select
    r.id,
    coalesce(r.reviewed_by, (select auth.uid())),
    trim(r.developer_reply),
    coalesce(r.developer_reply_language, 'fr'),
    coalesce(r.reviewed_at, r.updated_at, r.created_at)
from public.app_improvement_requests r
where nullif(trim(coalesce(r.developer_reply, '')), '') is not null
  and coalesce(r.reviewed_by, (select auth.uid())) is not null
  and not exists (
      select 1
      from public.app_improvement_replies h
      where h.request_id = r.id
        and h.created_at = coalesce(r.reviewed_at, r.updated_at, r.created_at)
  )
on conflict do nothing;

drop function if exists public.review_app_improvement(uuid,text,text,text);
drop function if exists private.review_app_improvement(uuid,text,text,text);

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
    v_reply text := trim(coalesce(p_developer_reply, ''));
    v_previous_reply text;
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

    select coalesce(developer_reply, '')
      into v_previous_reply
      from public.app_improvement_requests
     where id = p_request_id
     for update;

    if not found then
        raise exception 'Proposition introuvable.';
    end if;

    update public.app_improvement_requests
       set status = p_status,
           developer_reply = v_reply,
           developer_reply_language = v_language,
           reviewed_by = auth.uid(),
           reviewed_at = now(),
           updated_at = now()
     where id = p_request_id;

    -- Status-only reviews must not create duplicate history entries.
    if v_reply <> '' and v_reply is distinct from trim(coalesce(v_previous_reply, '')) then
        insert into public.app_improvement_replies (
            request_id, author_id, reply_text, reply_language
        ) values (
            p_request_id, auth.uid(), v_reply, v_language
        );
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
