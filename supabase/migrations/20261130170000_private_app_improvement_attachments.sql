-- Private photo attachments for app improvement requests.
alter table public.app_improvement_requests
    add column if not exists attachment_path text;

insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values (
    'app-improvement-attachments',
    'app-improvement-attachments',
    false,
    5242880,
    array['image/jpeg', 'image/png', 'image/webp']
)
on conflict (id) do update
set public = false,
    file_size_limit = 5242880,
    allowed_mime_types = array['image/jpeg', 'image/png', 'image/webp'];

drop policy if exists "Improvement authors upload own attachments" on storage.objects;
create policy "Improvement authors upload own attachments"
on storage.objects for insert to authenticated
with check (
    bucket_id = 'app-improvement-attachments'
    and (storage.foldername(name))[1] = auth.uid()::text
    and exists (
        select 1
        from public.app_improvement_requests r
        where r.id::text = (storage.foldername(name))[2]
          and r.user_id = auth.uid()
    )
);

drop policy if exists "Authors and developers read improvement attachments" on storage.objects;
create policy "Authors and developers read improvement attachments"
on storage.objects for select to authenticated
using (
    bucket_id = 'app-improvement-attachments'
    and exists (
        select 1
        from public.app_improvement_requests r
        where r.id::text = (storage.foldername(name))[2]
          and (
              r.user_id = auth.uid()
              or private.is_app_developer()
          )
    )
);

drop policy if exists "Developers delete improvement attachments" on storage.objects;
create policy "Developers delete improvement attachments"
on storage.objects for delete to authenticated
using (
    bucket_id = 'app-improvement-attachments'
    and private.is_app_developer()
);

create or replace function private.set_app_improvement_attachment(
    p_request_id uuid,
    p_attachment_path text
) returns boolean
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_user_id uuid;
begin
    if auth.uid() is null then
        raise exception 'Authentication required';
    end if;

    if p_attachment_path is not null then
        if char_length(p_attachment_path) > 512
           or split_part(p_attachment_path, '/', 1) <> auth.uid()::text
           or split_part(p_attachment_path, '/', 2) <> p_request_id::text
           or split_part(p_attachment_path, '/', 3) = ''
           or p_attachment_path like '%..%'
           or p_attachment_path like '%\\%'
        then
            raise exception 'Invalid attachment path';
        end if;

        if not exists (
            select 1
            from storage.objects o
            where o.bucket_id = 'app-improvement-attachments'
              and o.name = p_attachment_path
        ) then
            raise exception 'Attachment not found';
        end if;
    end if;

    select r.user_id into v_user_id
    from public.app_improvement_requests r
    where r.id = p_request_id
    for update;

    if not found then
        raise exception 'Suggestion not found';
    end if;

    if v_user_id <> auth.uid() and not private.is_app_developer() then
        raise exception 'Not allowed';
    end if;

    update public.app_improvement_requests
    set attachment_path = p_attachment_path,
        updated_at = now()
    where id = p_request_id;

    return true;
end;
$$;

create or replace function public.set_app_improvement_attachment(
    p_request_id uuid,
    p_attachment_path text
) returns boolean
language sql
security invoker
set search_path = ''
as $$
    select private.set_app_improvement_attachment(p_request_id, p_attachment_path);
$$;

revoke all on function public.set_app_improvement_attachment(uuid, text) from public, anon;
grant execute on function public.set_app_improvement_attachment(uuid, text) to authenticated;
revoke all on function private.set_app_improvement_attachment(uuid, text) from public, anon, authenticated;
grant execute on function private.set_app_improvement_attachment(uuid, text) to authenticated;

-- The existing developer-only delete RPC deletes the row. Remove its private
-- objects in the same transaction so no orphaned photo remains.
create or replace function private.cleanup_app_improvement_attachments()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
    delete from storage.objects
    where bucket_id = 'app-improvement-attachments'
      and (storage.foldername(name))[2] = old.id::text;
    return old;
end;
$$;

revoke all on function private.cleanup_app_improvement_attachments() from public, anon, authenticated;
drop trigger if exists cleanup_app_improvement_attachments on public.app_improvement_requests;
create trigger cleanup_app_improvement_attachments
after delete on public.app_improvement_requests
for each row execute function private.cleanup_app_improvement_attachments();
