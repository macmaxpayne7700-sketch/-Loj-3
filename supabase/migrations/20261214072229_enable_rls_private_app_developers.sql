-- Defense in depth for the developer allow-list.
-- Client roles receive no direct table privileges; trusted SECURITY DEFINER
-- functions owned by postgres continue to read the table as its owner.
alter table private.app_developers enable row level security;

revoke all on table private.app_developers from public, anon, authenticated;
