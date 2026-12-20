-- Remove unused direct SQL access for the public API role.
-- Public application tables are protected by RLS and no public policy targets anon.
-- Preserve all grants for authenticated and service_role.
REVOKE ALL PRIVILEGES ON ALL TABLES IN SCHEMA public FROM anon;
REVOKE EXECUTE ON ALL FUNCTIONS IN SCHEMA public FROM anon;
