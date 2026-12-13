-- Private, per-account transport for complete player-profile ZIP archives.
-- Objects are immutable/versioned: each upload uses a fresh UUID path, so UPDATE is not granted.
insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values (
  'player-profile-backups',
  'player-profile-backups',
  false,
  167772160,
  array['application/zip']::text[]
)
on conflict (id) do update
set
  name = excluded.name,
  public = false,
  file_size_limit = excluded.file_size_limit,
  allowed_mime_types = excluded.allowed_mime_types;

drop policy if exists "Users read own player profile backups" on storage.objects;
create policy "Users read own player profile backups"
  on storage.objects
  for select
  to authenticated
  using (
    bucket_id = 'player-profile-backups'
    and (storage.foldername(name))[1] = (select auth.uid())::text
  );

drop policy if exists "Users upload own player profile backups" on storage.objects;
create policy "Users upload own player profile backups"
  on storage.objects
  for insert
  to authenticated
  with check (
    bucket_id = 'player-profile-backups'
    and (storage.foldername(name))[1] = (select auth.uid())::text
  );

drop policy if exists "Users delete own player profile backups" on storage.objects;
create policy "Users delete own player profile backups"
  on storage.objects
  for delete
  to authenticated
  using (
    bucket_id = 'player-profile-backups'
    and (storage.foldername(name))[1] = (select auth.uid())::text
  );
