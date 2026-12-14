-- Cover the author-side foreign keys identified by Supabase's database linter.
-- These indexes avoid table scans when related users are deleted or updated.
create index if not exists alliance_member_notifications_author_user_id_idx
  on public.alliance_member_notifications (author_user_id);

create index if not exists alliance_messages_author_user_id_idx
  on public.alliance_messages (author_user_id);

create index if not exists app_improvement_replies_author_id_idx
  on public.app_improvement_replies (author_id);
