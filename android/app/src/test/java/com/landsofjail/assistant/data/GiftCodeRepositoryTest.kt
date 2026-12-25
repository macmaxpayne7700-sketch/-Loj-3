package com.landsofjail.assistant.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class GiftCodeRepositoryTest {
    @Test
    fun giftCodeSourceUrlsRequireHttpsKnownHostsAndStandardPort() {
        assertTrue(GiftCodeRepository.isAllowedGiftCodeSourceUrl(java.net.URL("https://guideloj.com/fr/codes")))
        assertTrue(GiftCodeRepository.isAllowedGiftCodeSourceUrl(java.net.URL("https://www.pocketgamer.com/lands-of-jail/codes/")))
        assertFalse(GiftCodeRepository.isAllowedGiftCodeSourceUrl(java.net.URL("http://guideloj.com/fr/codes")))
        assertFalse(GiftCodeRepository.isAllowedGiftCodeSourceUrl(java.net.URL("https://example.test/codes")))
        assertFalse(GiftCodeRepository.isAllowedGiftCodeSourceUrl(java.net.URL("https://guideloj.com:8443/fr/codes")))
        assertFalse(GiftCodeRepository.isAllowedGiftCodeSourceUrl(java.net.URL("https://user:pass@guideloj.com/fr/codes")))
    }

    @Test
    fun giftCodeRedirectsStayOnExplicitHttpsSourceHostAllowlist() {
        val origin = java.net.URL("https://guideloj.com/fr/codes")
        assertEquals(
            java.net.URL("https://guideloj.com/fr/home"),
            GiftCodeRepository.resolveAllowedGiftCodeRedirect(origin, "/fr/home")
        )
        assertEquals(
            java.net.URL("https://www.guideloj.com/fr/home"),
            GiftCodeRepository.resolveAllowedGiftCodeRedirect(origin, "https://www.guideloj.com/fr/home")
        )
        assertNull(GiftCodeRepository.resolveAllowedGiftCodeRedirect(origin, "http://guideloj.com/fr/home"))
        assertNull(GiftCodeRepository.resolveAllowedGiftCodeRedirect(origin, "https://127.0.0.1/private"))
        assertNull(GiftCodeRepository.resolveAllowedGiftCodeRedirect(origin, "https://example.test/"))
    }

    @Test
    fun initialCatalogSeparatesCommunityListedUnverifiedAndExpiredCodes() {
        val snapshot = GiftCodeRepository.initialSnapshot()
        val vip = snapshot.entries.firstOrNull { it.code == "VIP777" }
        val expired = snapshot.entries.firstOrNull { it.code == "ZYKtwu9hchxuSv" }
        val unverified = snapshot.entries.firstOrNull { it.code == "RuStore777" }
        val thanksgiving = snapshot.entries.firstOrNull { it.code == "N4HDYuJxkQKur5" }

        assertNotNull(vip)
        assertEquals("COMMUNITY_LISTED", vip?.status)
        assertEquals("21/09/2026", vip?.firstSeen)
        assertEquals("01/11/2026", vip?.lastChecked)
        assertTrue(vip?.expiresAt.isNullOrBlank())

        assertNotNull(expired)
        assertEquals("EXPIRED", expired?.status)
        assertEquals("26/09/2026", expired?.expiresAt)

        assertNotNull(unverified)
        assertEquals("UNVERIFIED", unverified?.status)
        assertNotNull(thanksgiving)
        assertEquals("EXPIRED", thanksgiving?.status)
        assertEquals("30/11/2025", thanksgiving?.expiresAt)
        assertTrue(thanksgiving?.source.orEmpty().contains("Thanksgiving 2025"))

        // Publication recency, not status, determines the first visible code.
        assertEquals("4AWwVMpUETEgzM", snapshot.entries.first().code)
        assertEquals("EXPIRED", snapshot.entries.first().status)
        val dated = snapshot.entries.mapNotNull { GiftCodeRepository.parseSourceDate(it.firstSeen) }
        assertEquals(dated.sortedDescending(), dated)
    }


    @Test
    fun latestReportedOfficialChannelCodeIsAvailableOfflineButNotClaimedAsVerified() {
        val entry = GiftCodeRepository.initialSnapshot().entries
            .first { it.code == "4AWwVMpUETEgzM" }

        assertEquals("EXPIRED", entry.status)
        assertEquals("26/11/2026", entry.firstSeen)
        assertEquals("30/11/2026", entry.expiresAt)
        assertTrue(entry.reward.isBlank())
        assertTrue(entry.note.contains("Non testé par l'application"))
        assertTrue(entry.note.contains("fuseau UTC inconnu"))
        assertTrue(entry.note.contains("Date d'expiration publiée dépassée"))
    }

    @Test
    fun firstSeenDateSortPutsNewestCodeFirstWithoutHidingValidityStatus() {
        val entries = listOf(
            GiftCodeEntry("OLD_ACTIVE", "COMMUNITY_LISTED", "source", firstSeen = "01/10/2026"),
            GiftCodeEntry("NEW_EXPIRED", "EXPIRED", "source", firstSeen = "14/12/2026"),
            GiftCodeEntry("NEW_REVIEW", "NEEDS_REVIEW", "source", firstSeen = "14/12/2026"),
            GiftCodeEntry("NO_DATE", "UNVERIFIED", "source")
        )

        val sorted = GiftCodeRepository.sortByFirstSeenDate(entries)

        assertEquals(listOf("NEW_REVIEW", "NEW_EXPIRED", "OLD_ACTIVE", "NO_DATE"), sorted.map { it.code })
        assertEquals("EXPIRED", sorted[1].status)
        assertEquals("COMMUNITY_LISTED", sorted[2].status)
    }

    @Test
    fun frenchGuideLojIsRegisteredAsThePrimaryGuideSource() {
        assertEquals("https://guideloj.com/fr/codes", GiftCodeRepository.GUIDE_URL)
        assertEquals("https://guideloj.com/fr/home", GiftCodeRepository.GUIDE_HOME_URL)
        val snapshot = GiftCodeRepository.initialSnapshot()
        val code = snapshot.entries.first { it.code == "loj3579" }
        assertTrue(code.reward.contains("5 cartes de ravitaillement avancées"))
        assertTrue(code.reward.contains("3 accélérateurs universels"))
    }

    @Test
    fun alliancePortalGiftCodeFeedIsRegisteredAndExplicitCodeMarkupIsExtracted() {
        val html = """
            <h1>Gift codes</h1>
            <h2><code>4AWwVMpUETEgzM</code></h2>
            <p>Published 26.11.2026</p>
            <p>Published expiry date: 30.11.2026. 23:59 Server Time</p>
        """.trimIndent()

        assertEquals("https://loj.dookee.ru/en/codes/", GiftCodeRepository.ALLIANCE_PORTAL_URL)
        val parsed = GiftCodeRepository.extractCandidatesFromHtml(html)
        assertTrue(parsed.any { it.first == "4AWwVMpUETEgzM" })
    }

    @Test
    fun mrGuiderDecemberCodesAreIncludedWithoutClaimingUnverifiedCodesAreActive() {
        val entries = GiftCodeRepository.initialSnapshot().entries.associateBy { it.code }

        val pc = entries.getValue("LOJplayonPC")
        assertEquals("UNVERIFIED", pc.status)
        assertTrue(pc.source.contains("MrGuider"))
        assertEquals("19/12/2026", pc.lastChecked)

        val valentine = entries.getValue("LOJValentine214")
        assertEquals("NEEDS_REVIEW", valentine.status)
        assertTrue(valentine.source.contains("MrGuider"))
        assertTrue(valentine.note.contains("contradictoire"))
        assertTrue(valentine.expiresAt.isBlank())
    }

    @Test
    fun catalogPreservesCaseSensitiveCodesAndContradictoryReports() {
        val snapshot = GiftCodeRepository.initialSnapshot()
        val lowerCaseCode = snapshot.entries.firstOrNull { it.code == "loj777" }
        val conflicting = snapshot.entries.firstOrNull { it.code == "LOJCANDY49" }
        val thirdParty = snapshot.entries.firstOrNull { it.code == "GuZQdq1KnWQJMx" }

        assertNotNull(lowerCaseCode)
        assertNotNull(conflicting)
        assertEquals("EXPIRED", conflicting?.status)
        assertEquals("02/11/2025", conflicting?.expiresAt)
        assertEquals("UNVERIFIED", thirdParty?.status)
        assertFalse(snapshot.entries.any { it.code == "LOJ777" })
    }
    @Test
    fun parserFindsCodesInContextualListsButIgnoresOrdinaryUppercaseText() {
        val html = """
            <h2>Active gift codes</h2>
            <ul><li>Gift codes: LOJNOW and JAIL2026</li></ul>
            <p>Our latest rewards include DIAMONDS and HEROES.</p>
            <li>Expired codes: OLD2025</li>
        """.trimIndent()

        val parsed = GiftCodeRepository.extractCandidatesFromHtml(html)
            .associateBy { it.first }

        assertTrue(parsed.containsKey("LOJNOW"))
        assertTrue(parsed.containsKey("JAIL2026"))
        assertTrue(parsed.containsKey("OLD2025"))
        assertFalse(parsed.containsKey("DIAMONDS"))
        assertFalse(parsed.containsKey("HEROES"))
    }

    @Test
    fun parserRecognizesFrenchActiveAndExpiredGiftCodeHeadings() {
        val html = """
            <h2>Codes cadeaux actifs</h2>
            <ul><li>LOJ2026FR</li><li>JAIL2026FR</li></ul>
            <h2>Récompenses récentes</h2>
            <ul><li>HERO2026FR</li></ul>
            <h2>Codes expirés</h2>
            <ul><li>OLD2026FR</li></ul>
        """.trimIndent()

        val parsed = GiftCodeRepository.extractCandidatesFromHtml(html).associateBy { it.first }

        assertTrue(parsed.containsKey("LOJ2026FR"))
        assertTrue(parsed.containsKey("JAIL2026FR"))
        assertFalse(parsed.containsKey("HERO2026FR"))
        assertTrue(parsed.containsKey("OLD2026FR"))
        assertTrue(parsed.getValue("OLD2026FR").second.contains("codes expir"))
    }

    @Test
    fun parserKeepsExplicitCodeTagsEvenWithoutNearbyHeading() {
        val html = "<div><code>AbC123xy</code></div>"
        val parsed = GiftCodeRepository.extractCandidatesFromHtml(html)
        assertTrue(parsed.any { it.first == "AbC123xy" })
    }

    @Test
    fun laterExpiredSectionReportDowngradesListedCodeToReviewButNeverClaimsExpired() {
        val listed = GiftCodeEntry(
            code = "LOJ777",
            status = "COMMUNITY_LISTED",
            source = "GuideLOJ",
            note = "Code rapporté par une source communautaire."
        )
        val reviewed = GiftCodeRepository.mergeSourceCandidate(
            listed, "LOJ777", "LOJ XLab", "26/11/2026", looksExpired = true
        )
        assertEquals("NEEDS_REVIEW", reviewed.status)
        assertTrue(reviewed.source.contains("GuideLOJ"))
        assertTrue(reviewed.source.contains("LOJ XLab"))
        assertTrue(reviewed.note.contains("codes expirés"))

        val alreadyExpired = GiftCodeRepository.mergeSourceCandidate(
            reviewed.copy(status = "EXPIRED"), "LOJ777", "Pocket Gamer", "", looksExpired = true
        )
        assertEquals("EXPIRED", alreadyExpired.status)

        val ordinaryMention = GiftCodeRepository.mergeSourceCandidate(
            listed, "LOJ777", "Pocket Gamer", "", looksExpired = false
        )
        assertEquals("COMMUNITY_LISTED", ordinaryMention.status)
    }

    @Test
    fun onlyPublishedExpiryDatesCanAutomaticallyMoveCodesToExpired() {
        val entries = listOf(
            GiftCodeEntry("EXPIRED1", "NEEDS_REVIEW", "source", expiresAt = "24/11/2026"),
            GiftCodeEntry("TODAY1", "NEEDS_REVIEW", "source", expiresAt = "25/11/2026"),
            GiftCodeEntry("FUTURE1", "NEEDS_REVIEW", "source", expiresAt = "30/11/2026"),
            GiftCodeEntry("NO_DATE", "UNVERIFIED", "source"),
            GiftCodeEntry("NO_GUESS", "COMMUNITY_LISTED", "source", note = "Aucune expiration annoncée")
        )

        val updated = GiftCodeRepository.applyPublishedExpiryDates(
            entries,
            LocalDate.of(2026, 11, 25)
        ).associateBy { it.code }

        assertEquals("EXPIRED", updated.getValue("EXPIRED1").status)
        assertEquals("EXPIRED", updated.getValue("TODAY1").status)
        assertEquals("NEEDS_REVIEW", updated.getValue("FUTURE1").status)
        assertEquals("UNVERIFIED", updated.getValue("NO_DATE").status)
        assertEquals("COMMUNITY_LISTED", updated.getValue("NO_GUESS").status)
        assertTrue(updated.getValue("EXPIRED1").note.contains("expiration"))
    }

    @Test
    fun alreadyUsedIsPlayerStatePreservedWithoutChangingSourceValidity() {
        val initial = GiftCodeSnapshot(entries = listOf(
            GiftCodeEntry("LOJ777", "COMMUNITY_LISTED", "Community source")
        ))
        val used = GiftCodeRepository.markAsUsed(initial, "LOJ777", true)
        val entry = used.entries.single()
        assertEquals("ALREADY_USED", entry.playerStatus)
        assertEquals("COMMUNITY_LISTED", entry.status)

        val reset = GiftCodeRepository.markAsUsed(used, "LOJ777", false)
        assertEquals("", reset.entries.single().playerStatus)
        assertEquals("COMMUNITY_LISTED", reset.entries.single().status)
    }

    @Test
    fun markingGiftCodeUsedDoesNotChangeCaseVariant() {
        val initial = GiftCodeSnapshot(entries = listOf(
            GiftCodeEntry("loj777", "COMMUNITY_LISTED", "source"),
            GiftCodeEntry("LOJ777", "UNVERIFIED", "another source")
        ))

        val updated = GiftCodeRepository.markAsUsed(initial, "loj777", true)

        assertEquals("ALREADY_USED", updated.entries[0].playerStatus)
        assertEquals("", updated.entries[1].playerStatus)
        assertEquals("UNVERIFIED", updated.entries[1].status)
    }

    @Test
    fun htmlCandidateExtractionPreservesCodesThatDifferOnlyByCase() {
        val html = """
            <h2>Active gift codes</h2>
            <ul><li>loj777</li><li>LOJ777</li></ul>
        """.trimIndent()

        val codes = GiftCodeRepository.extractCandidatesFromHtml(html).map { it.first }

        assertTrue(codes.contains("loj777"))
        assertTrue(codes.contains("LOJ777"))
    }

    @Test
    fun parsesSupportedExpiryDateFormatsWithoutGuessingInvalidDates() {
        val entries = listOf(
            GiftCodeEntry("SLASH", "UNVERIFIED", "source", expiresAt = "24/11/2026"),
            GiftCodeEntry("DOT", "UNVERIFIED", "source", expiresAt = "24.11.2026"),
            GiftCodeEntry("DASH", "UNVERIFIED", "source", expiresAt = "24-11-2026"),
            GiftCodeEntry("ISO", "UNVERIFIED", "source", expiresAt = "2026-11-24"),
            GiftCodeEntry("INVALID", "UNVERIFIED", "source", expiresAt = "31/02/2026")
        )
        val updated = GiftCodeRepository.applyPublishedExpiryDates(
            entries,
            LocalDate.of(2026, 11, 25)
        ).associateBy { it.code }

        listOf("SLASH", "DOT", "DASH", "ISO").forEach {
            assertEquals("EXPIRED", updated.getValue(it).status)
        }
        assertEquals("UNVERIFIED", updated.getValue("INVALID").status)
    }

    @Test
    fun sourceCheckDatesUseStrictCalendarValidation() {
        assertEquals(LocalDate.of(2026, 11, 26), GiftCodeRepository.parseSourceDate("26/11/2026"))
        assertEquals(LocalDate.of(2026, 11, 26), GiftCodeRepository.parseSourceDate("Nov 26, 2026"))
        assertEquals(LocalDate.of(2026, 11, 26), GiftCodeRepository.parseSourceDate("26 novembre 2026"))
        assertNull(GiftCodeRepository.parseSourceDate("31/02/2026"))
        assertNull(GiftCodeRepository.parseSourceDate("32/11/2026"))
        assertNull(GiftCodeRepository.parseSourceDate("not a date"))
    }

    @Test
    fun alliancePortalCodeMarkupPreservesExplicitExpiryAndComparisonDate() {
        val html = """
            <p>Lists compared 26.11.2026</p>
            <h2><code>4AWwVMpUETEgzM</code></h2>
            <p>Published 26.11.2026</p>
            <p>Reward contents are not specified.</p>
            <p>Published expiry date: 30.11.2026. 23:59 Server Time; its UTC offset is not established.</p>
        """.trimIndent()

        val candidate = GiftCodeRepository.extractCandidatesFromHtml(html)
            .first { it.first == "4AWwVMpUETEgzM" }

        assertTrue(candidate.second.contains("published expiry date"))
        assertEquals("30/11/2026", GiftCodeRepository.parsePublishedExpiryDate(candidate.second))
        assertEquals(
            LocalDate.of(2026, 11, 26),
            GiftCodeRepository.parseSourceDate("26.11.2026")
        )
    }

    @Test
    fun explicitExpiredSectionWithoutAnExpiryDateRequiresReviewInsteadOfGuessing() {
        val entry = GiftCodeRepository.mergeSourceCandidate(
            null, "OLD2026", "Alliance Portal", "26/11/2026", looksExpired = true
        )

        assertEquals("NEEDS_REVIEW", entry.status)
        assertTrue(entry.expiresAt.isBlank())
    }

    @Test
    fun parserInheritsGiftCodeContextFromSectionHeadingsOnlyWithinThatSection() {
        val html = """
            <h2>Active Gift Codes</h2>
            <ul><li>LOJ2026A</li><li>JAIL2026B</li></ul>
            <h2>Latest rewards</h2>
            <ul><li>DIAMONDS2026</li><li>HEROES2026</li></ul>
            <h2>Expired Codes</h2>
            <ul><li>OLD2026A</li></ul>
        """.trimIndent()

        val parsed = GiftCodeRepository.extractCandidatesFromHtml(html).associateBy { it.first }

        assertTrue(parsed.containsKey("LOJ2026A"))
        assertTrue(parsed.containsKey("JAIL2026B"))
        assertFalse(parsed.containsKey("DIAMONDS2026"))
        assertFalse(parsed.containsKey("HEROES2026"))
        assertTrue(parsed.getValue("OLD2026A").second.contains("expired codes"))
    }


    @Test
    fun communityMentionsNeverPromoteAnUnverifiedCodeToConfirmedOrActive() {
        val first = GiftCodeRepository.mergeSourceCandidate(
            null, "NEWCODE2026", "Pocket Gamer", "01/12/2026", looksExpired = false
        )
        assertEquals("UNVERIFIED", first.status)
        assertTrue(first.expiresAt.isBlank())

        val second = GiftCodeRepository.mergeSourceCandidate(
            first, "NEWCODE2026", "GuideLOJ", "01/12/2026", looksExpired = false
        )
        val third = GiftCodeRepository.mergeSourceCandidate(
            second, "NEWCODE2026", "LOJ XLab", "01/12/2026", looksExpired = false
        )

        assertEquals("UNVERIFIED", third.status)
        assertTrue(third.source.contains("Pocket Gamer"))
        assertTrue(third.source.contains("GuideLOJ"))
        assertTrue(third.source.contains("LOJ XLab"))
        assertTrue(third.expiresAt.isBlank())
        assertFalse(third.status in setOf("CONFIRMED", "ACTIVE", "OFFICIAL"))
    }

    @Test
    fun anExpiredSectionWithoutAnExplicitDateCannotInventAnExpiry() {
        val candidate = GiftCodeRepository.mergeSourceCandidate(
            null, "OLDLISTED2026", "GuideLOJ", "01/12/2026", looksExpired = true
        )
        assertEquals("NEEDS_REVIEW", candidate.status)
        assertTrue(candidate.expiresAt.isBlank())

        val repeated = GiftCodeRepository.mergeSourceCandidate(
            candidate, "OLDLISTED2026", "Pocket Gamer", "01/12/2026", looksExpired = true
        )
        assertEquals("NEEDS_REVIEW", repeated.status)
        assertTrue(repeated.expiresAt.isBlank())
        assertFalse(repeated.status == "EXPIRED")
    }


    @Test
    fun aTotalSourceOutageDoesNotCountAsASuccessfulRefresh() {
        val allFailed = GiftCodeSnapshot(sourceErrors = List(GiftCodeRepository.COMMUNITY_SOURCE_COUNT) { "source unavailable" })
        val partialSuccess = GiftCodeSnapshot(sourceErrors = List(GiftCodeRepository.COMMUNITY_SOURCE_COUNT - 1) { "source unavailable" })

        assertFalse(GiftCodeRepository.hasSuccessfulSourceRefresh(allFailed))
        assertTrue(GiftCodeRepository.hasSuccessfulSourceRefresh(partialSuccess))
        assertTrue(GiftCodeRepository.hasSuccessfulSourceRefresh(GiftCodeSnapshot()))
    }

    @Test
    fun automaticRefreshIsThrottledForSixHoursButAllowsFirstOpenAndClockCorrection() {
        val interval = GiftCodeRepository.AUTO_REFRESH_INTERVAL_MS
        assertTrue(GiftCodeRepository.shouldAutoRefresh(0L, 1_000L))
        assertFalse(GiftCodeRepository.shouldAutoRefresh(10_000L, 10_000L + interval - 1L))
        assertTrue(GiftCodeRepository.shouldAutoRefresh(10_000L, 10_000L + interval))
        assertTrue(GiftCodeRepository.shouldAutoRefresh(20_000L, 19_000L))
    }
    @Test
    fun sourceCheckedDateParserRecognizesGuideLojRecordedVerificationLabel() {
        val html = """
            <div>Available codes</div>
            <p>Last recorded verification: 02/12/2026</p>
        """.trimIndent()

        assertEquals("02/12/2026", GiftCodeRepository.extractSourceCheckedDate(html))
        assertEquals(
            "26.11.2026",
            GiftCodeRepository.extractSourceCheckedDate("<p>Lists compared 26.11.2026</p>")
        )
        assertEquals(
            "",
            GiftCodeRepository.extractSourceCheckedDate("<p>Available codes</p>")
        )
    }

    @Test
    fun secondaryGiftCodeCatalogsAreRegisteredForInternalCrossChecking() {
        assertEquals("https://lojwiki.com/codes/", GiftCodeRepository.LOJ_WIKI_URL)
        assertEquals("https://9to5gaming.com/lands-of-jail-codes/", GiftCodeRepository.NINE_TO_FIVE_GAMING_URL)

        val wikiHtml = """
            <h2>Active Lands of Jail codes</h2>
            <ul><li>VIP777</li><li>LOJ3648</li></ul>
        """.trimIndent()
        val gamingHtml = """
            <h2>All Lands of Jail Codes</h2>
            <ul><li>VIP777</li><li>4AWwVMpUETEgzM (Valid till November 30, 2026)</li></ul>
            <h2>Expired Lands of Jail Codes</h2>
            <ul><li>OLD2026</li></ul>
        """.trimIndent()

        assertTrue(GiftCodeRepository.extractCandidatesFromHtml(wikiHtml).any { it.first == "VIP777" })
        val gaming = GiftCodeRepository.extractCandidatesFromHtml(gamingHtml).associateBy { it.first }
        assertTrue(gaming.containsKey("4AWwVMpUETEgzM"))
        assertTrue(gaming.getValue("OLD2026").second.contains("expired"))
        assertEquals("30/11/2026", GiftCodeRepository.parsePublishedExpiryDate(
            gaming.getValue("4AWwVMpUETEgzM").second
        ))
        assertEquals(
            "30/11/2026",
            GiftCodeRepository.parsePublishedExpiryDate("4AWwVMpUETEgzM — Free Rewards (Valid till November 30, 2026)")
        )
        assertEquals(
            "02/11/2026",
            GiftCodeRepository.parsePublishedExpiryDate("VUBhpc4ec7cNwP — Expires: November 2, 2026")
        )
        assertEquals(
            "30/11/2026",
            GiftCodeRepository.parsePublishedExpiryDate("valid till november 30, 2026")
        )
    }


    @Test
    fun giftCodeSourceReaderAcceptsContentAtTheConfiguredLimit() {
        val content = "x".repeat(64)
        assertEquals(content, GiftCodeRepository.readBoundedUtf8(
            java.io.ByteArrayInputStream(content.toByteArray(Charsets.UTF_8)),
            maxBytes = content.toByteArray(Charsets.UTF_8).size
        ))
    }

    @Test
    fun giftCodeSourceReaderRejectsContentBeyondTheConfiguredLimit() {
        val input = java.io.ByteArrayInputStream("12345".toByteArray(Charsets.UTF_8))
        try {
            GiftCodeRepository.readBoundedUtf8(input, maxBytes = 4)
            throw AssertionError("Oversized source should be rejected.")
        } catch (expected: java.io.IOException) {
            assertTrue(expected.message.orEmpty().contains("size limit"))
        }
    }

    @Test
    fun giftCodeSourceReaderRejectsNonPositiveLimits() {
        try {
            GiftCodeRepository.readBoundedUtf8(
                java.io.ByteArrayInputStream(byteArrayOf()),
                maxBytes = 0
            )
            throw AssertionError("A zero-byte limit should be rejected.")
        } catch (expected: IllegalArgumentException) {
            assertTrue(expected.message.orEmpty().contains("positive"))
        }
    }

    @Test
    fun sourceFetchCapturesOrdinaryExceptionsForOtherSourcesToContinue() {
        val result = GiftCodeRepository.fetchSourceResult("catalog") {
            throw java.io.IOException("offline")
        }
        assertEquals("catalog", result.first)
        assertTrue(result.second.isFailure)
        assertTrue(result.second.exceptionOrNull() is java.io.IOException)
    }

    @Test
    fun sourceFetchRethrowsCoroutineCancellation() {
        val cancellation = java.util.concurrent.CancellationException("cancelled")
        try {
            GiftCodeRepository.fetchSourceResult("catalog") { throw cancellation }
            throw AssertionError("Cancellation must propagate.")
        } catch (actual: java.util.concurrent.CancellationException) {
            assertTrue(actual === cancellation)
        }
    }

    @Test
    fun sourceFetchRethrowsFatalJvmErrors() {
        val fatal = LinkageError("broken runtime linkage")
        try {
            GiftCodeRepository.fetchSourceResult("catalog") { throw fatal }
            throw AssertionError("Fatal JVM errors must propagate.")
        } catch (actual: LinkageError) {
            assertTrue(actual === fatal)
        }
    }

}
