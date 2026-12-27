package com.landsofjail.assistant.ui

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AllianceMembershipRecoveryTest {
    private fun readProjectFile(relativePath: String): String {
        val roots = generateSequence(File(System.getProperty("user.dir"))) { it.parentFile }
            .take(6)
        return roots.map { File(it, relativePath) }.firstOrNull { it.isFile }?.readText()
            ?: error("Cannot locate $relativePath for membership recovery audit")
    }

    @Test
    fun membershipRecoveryReadsOnlyTheAuthenticatedUsersServerMemberships() {
        val repository = readProjectFile(
            "android/app/src/main/java/com/landsofjail/assistant/data/SupabaseAuthRepository.kt"
        )
        assertTrue(repository.contains("suspend fun fetchMyAllianceMemberships()"))
        assertTrue(repository.contains("alliance_members?select=alliance_id,game_rank&user_id=eq."))
        assertTrue(repository.contains("suspend fun fetchMyAllianceJoinRequests()"))
        assertTrue(repository.contains("alliance_join_requests?select=id,alliance_id,player_name,requested_rank,status,created_at&user_id=eq."))
    }

    @Test
    fun unlinkedAllianceScreenCanRecoverExistingMembershipWithoutAnotherInvite() {
        val screen = readProjectFile(
            "android/app/src/main/java/com/landsofjail/assistant/ui/AllianceScreenRestored.kt"
        )
        assertTrue(screen.contains("refreshMyAllianceData()"))
        assertTrue(screen.contains("val cloudUserId = cloud.currentSession()?.user_id.orEmpty()"))
        assertTrue(screen.contains("LaunchedEffect(linkedAllianceId, cloudUserId)"))
        assertTrue(screen.contains("var cloudInitialLoading by remember { mutableStateOf(false) }"))
        assertTrue(screen.contains("cloudInitialLoading = true"))
        assertTrue(screen.contains("cloudInitialLoading = false"))
        assertTrue(screen.contains("enabled = !cloudBusy && !cloudInitialLoading"))
        assertTrue(screen.contains("OutlinedButton(\n                        enabled = !cloudBusy && !cloudInitialLoading,\n                        onClick = {"))
        assertTrue(screen.contains("Récupérer mes adhésions et demandes cloud"))
        assertTrue(screen.contains("onLinkedAllianceIdChange(membership.allianceId)"))
        assertTrue(screen.contains("Adhésions déjà enregistrées pour ce compte"))
    }

    @Test
    fun playerCanSubmitAndTrackTheirOwnJoinRequestUntilMembershipCanBeLinked() {
        val screen = readProjectFile(
            "android/app/src/main/java/com/landsofjail/assistant/ui/AllianceScreenRestored.kt"
        )
        assertTrue(screen.contains("cloud.submitAllianceJoinRequest(server, alliance, player, requestedRank?.name ?: \"\""))
        assertTrue(screen.contains("cloud.fetchMyAllianceJoinRequests()"))
        assertTrue(screen.contains("En attente de validation"))
        assertTrue(screen.contains("Approuvée — actualise tes adhésions pour la lier."))
        assertTrue(screen.contains("request.status == \"pending\""))
        assertTrue(screen.contains("request.status == \"approved\""))
        assertTrue(screen.contains("cloud.reviewAllianceJoinRequest(request.id, true, approvedRank)"))
        assertTrue(screen.contains("cloud.transferAllianceR5(requestAllianceId, member.id)"))
        assertTrue(screen.contains("member.rank == AllianceRank.R4"))
    }
}
