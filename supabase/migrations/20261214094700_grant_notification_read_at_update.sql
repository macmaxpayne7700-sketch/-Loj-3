-- Allow members to update only the read timestamp on their own active-alliance notifications.
-- Row access remains restricted by the existing SELECT and UPDATE RLS policies.
grant update (read_at) on table public.alliance_member_notifications to authenticated;
