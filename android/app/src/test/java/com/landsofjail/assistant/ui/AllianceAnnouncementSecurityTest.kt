package com.landsofjail.assistant.ui

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AllianceAnnouncementSecurityTest {
    private fun readProjectFile(relativePath: String): String {
        val roots = generateSequence(File(System.getProperty("user.dir"))) { it.parentFile }
            .take(6)
        return roots.map { File(it, relativePath) }.firstOrNull { it.isFile }?.readText()
            ?: error("Cannot locate $relativePath for alliance security audit")
    }

    @Test
    fun migrationRestrictsOfficerMessagesAndMemberInboxToTheirOwners() {
        val migration = readProjectFile(
            "supabase/migrations/20261204090600_secure_officer_messages_and_member_inbox.sql"
        )
        assertTrue(migration.contains("m.game_rank in ('R4', 'R5')"))
        assertTrue(migration.contains("recipient_user_id = (select auth.uid())"))
        assertTrue(migration.contains("alter table public.alliance_member_notifications enable row level security"))
        assertTrue(migration.contains("revoke all on public.alliance_member_notifications from anon, authenticated"))
        assertTrue(migration.contains("grant update (read_at) on public.alliance_member_notifications to authenticated"))
        assertTrue(migration.contains("with check ("))
        assertTrue(migration.contains("m.user_id = (select auth.uid())"))
    }

    @Test
    fun announcementBroadcastDerivesRecipientsFromCurrentAllianceMembership() {
        val migration = readProjectFile(
            "supabase/migrations/20261204090600_secure_officer_messages_and_member_inbox.sql"
        )
        assertTrue(migration.contains("if coalesce(p_send_to_all, false) then"))
        assertTrue(migration.contains("from public.alliance_members m"))
        assertTrue(migration.contains("where m.alliance_id = p_alliance_id"))
        assertTrue(migration.contains("m.user_id, v_message_id"))
        assertTrue(migration.contains("Only R4 and R5 members can publish alliance announcements"))
        assertTrue(migration.contains("Only the current R5 can pin an alliance announcement"))
    }

    @Test
    fun androidSeparatesOfficerToolsFromMemberNotificationsAndGatesR5Actions() {
        val screen = readProjectFile(
            "android/app/src/main/java/com/landsofjail/assistant/ui/AllianceScreenRestored.kt"
        )
        assertTrue(screen.contains("permissions.canManageAlliance"))
        assertTrue(screen.contains("permissions.canManageRanks"))
        assertTrue(screen.contains("permissions.canManageMessages"))
        assertTrue(screen.contains("cloud.setAllianceMessagePinned"))
        assertTrue(screen.contains("cloud.deleteAllianceMessage"))
        assertTrue(screen.contains("fetchAllianceMemberNotifications"))
        assertTrue(screen.contains("markAllianceNotificationRead"))
        assertTrue(screen.contains("announcementPinned && permissions.canManageMessages"))
    }

    @Test
    fun pushFunctionFiltersInboxRecipientsAgainstActiveAllianceMembers() {
        val edgeFunction = readProjectFile("supabase/functions/send-alliance-push/index.ts")
        assertTrue(edgeFunction.contains(".from(\"alliance_member_notifications\")"))
        assertTrue(edgeFunction.contains(".from(\"alliance_members\")"))
        assertTrue(edgeFunction.contains(".in(\"user_id\", recipients)"))
        assertTrue(edgeFunction.contains("activeRecipientIds"))
        assertTrue(edgeFunction.contains("Only alliance officers may send announcements"))
    }
}
