package com.landsofjail.assistant.ui

import com.landsofjail.assistant.model.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DashboardLayoutTest {
    @Test
    fun dashboardSectionRhythmScalesFromPhoneToTablet() {
        assertEquals(16, dashboardSectionSpacing(390))
        assertEquals(20, dashboardSectionSpacing(720))
        assertEquals(24, dashboardSectionSpacing(1440))
    }

    @Test
    fun resourceAndEventPanelsGainSpaceOnWideTablets() {
        assertEquals(12, dashboardResourceEventGap(959))
        assertEquals(18, dashboardResourceEventGap(1080))
        assertEquals(24, dashboardResourceEventGap(1440))
        assertEquals(1.15f to 0.85f, dashboardResourceEventWeights(1080))
        assertEquals(1.1f to 0.9f, dashboardResourceEventWeights(1200))
    }

    @Test
    fun heroBannerHeightUsesClearPhoneAndTabletSteps() {
        assertEquals(148, dashboardHeroBannerHeightDp(359))
        assertEquals(156, dashboardHeroBannerHeightDp(390))
        assertEquals(176, dashboardHeroBannerHeightDp(500))
        assertEquals(190, dashboardHeroBannerHeightDp(700))
        assertEquals(210, dashboardHeroBannerHeightDp(900))
        assertEquals(230, dashboardHeroBannerHeightDp(1100))
        assertEquals(250, dashboardHeroBannerHeightDp(1360))
    }

    @Test
    fun playerIdentityKeepsAllianceAndRankTogetherAndServerSeparate() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .first { it.isFile }.readText()
        val allianceStripStart = screen.indexOf("if (allianceName.isNotBlank() || allianceRank.isNotBlank())")
        val powerSectionStart = screen.indexOf("// La puissance appartient", allianceStripStart)
        assertTrue(allianceStripStart >= 0)
        assertTrue(powerSectionStart > allianceStripStart)
        val allianceStrip = screen.substring(allianceStripStart, powerSectionStart)
        assertTrue(allianceStrip.contains("allianceName"))
        assertTrue(allianceStrip.contains("allianceRank"))
        assertTrue(allianceStrip.contains("Icons.Outlined.Shield"))
    }

    @Test
    fun ultraWideTabletsReceiveMoreDashboardCanvasWidth() {
        assertEquals(1200, dashboardContentMaxWidth(1439))
        assertEquals(1360, dashboardContentMaxWidth(1440))
        assertEquals(1360, dashboardContentMaxWidth(1600))
    }

    @Test
    fun overviewUsesOnlyAsManyColumnsAsThereAreStatCards() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        val overview = screen.substringAfter("val stats = listOf(").substringBefore("Column(verticalArrangement = Arrangement.spacedBy(8.dp))")
        assertTrue("The stat grid must cap its column count at the number of visible cards", overview.contains("minOf(dashboardStatColumnCount(maxWidth.value.toInt()), stats.size)"))
    }

    @Test
    fun dashboardHeaderDoesNotDuplicateAllianceAlreadyShownInPlayerIdentity() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        val header = screen.substringAfter("LazyColumn(").substringBefore("// Game identity is sourced")
        val identity = screen.substringAfter("// Game identity is sourced").substringBefore("// Le rôle et les priorités appartiennent au même suivi Coach.")
        assertTrue("The compact brand header should not repeat alliance metadata", !header.contains("allianceName.trim()"))
        assertTrue("The player identity remains the single source of visible alliance and rank", identity.contains("allianceName.isNotBlank()") && identity.contains("allianceRank.isNotBlank()"))
    }

    @Test
    fun phoneAndCompactWidthsUseTwoShortcutColumns() {
        assertEquals(2, dashboardShortcutColumnCount(360))
        assertEquals(2, dashboardShortcutColumnCount(600))
        assertEquals(2, dashboardShortcutColumnCount(719))
    }

    @Test
    fun tabletWidthsUseThreeOrFourShortcutColumnsByAvailableSpace() {
        assertEquals(3, dashboardShortcutColumnCount(720))
        assertEquals(3, dashboardShortcutColumnCount(900))
        assertEquals(3, dashboardShortcutColumnCount(959))
        assertEquals(4, dashboardShortcutColumnCount(960))
        assertEquals(4, dashboardShortcutColumnCount(1079))
        assertEquals(4, dashboardShortcutColumnCount(1080))
        assertEquals(4, dashboardShortcutColumnCount(1200))
    }
    fun dashboardHeaderUsesTheSeasonalWolfMedallionWithoutChangingSettingsAction() {
        val screen = java.io.File("src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt").readText()
        assertTrue("Header should show a circular wolf medallion", screen.contains(".size(50.dp)") && screen.contains("Brush.sweepGradient") && screen.contains("SeasonalLauncherIcon.drawableForMonth(java.util.Calendar.getInstance()"))
        assertTrue("Coach identity should use a larger wolf medallion", screen.contains(".size(58.dp)") && screen.contains("Coach wolf mascot"))
        assertTrue("Settings must remain directly accessible", screen.contains("IconButton(onClick = onOpenSettings)"))
    }

    @Test
    fun quickAccessHeadingUsesTheRaisedNordicPlaqueLanguage() {
        val screen = java.io.File("src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt").readText()
        assertTrue("Quick access heading should use a raised gold/ice plaque", screen.contains("Quick access") && screen.contains("Color(0xFFFFE6A3), dashboardGold, dashboardIce, dashboardGold"))
        assertTrue("Quick access plaque should retain its blue layered surface", screen.contains("Color(0xFF245F8B), Color(0xFF123D62), Color(0xFF09233D)"))
        assertTrue("All shortcut cards remain rendered", screen.contains("dashboardShortcuts.chunked(columns)"))
    }

    @Test
    fun dashboardKeepsEightQuickAccessShortcutsAlongsideDropdownNavigation() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        val chrome = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/AssistantNavigationChrome.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate AssistantNavigationChrome.kt")
        val app = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/LandsOfJailApp.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate LandsOfJailApp.kt")
        assertTrue("The dashboard must render its quick-access section", screen.contains("dashboardShortcuts.chunked(columns)"))
        assertTrue("The quick-access section title must be visible", screen.contains("dashboardText(currentLang, \"Accès rapide\""))
        listOf("onClick = onOpenHeroes", "onClick = onOpenRobots", "onClick = onOpenResources",
            "onClick = onOpenEvents", "onClick = onOpenCodes", "onClick = onOpenIdeas",
            "onClick = onOpenAlliance", "onClick = onOpenSettings").forEach { callback ->
            assertTrue("The existing shortcut action $callback must remain wired", screen.contains(callback))
        }
        assertTrue("Every shortcut must retain a minimum 92dp touch target", screen.contains(".heightIn(min = 92.dp)"))
        listOf("TABLEAU", "HEROS", "ROBOTS", "RESSOURCES", "CONSEILS", "CODES", "IDEES", "PARAMETRES", "ALLIANCE").forEach { tab ->
            assertTrue("The existing $tab destination must remain available", app.contains(tab))
        }
        assertTrue("The second navigation path must remain a dropdown", chrome.contains("DropdownMenu(") && chrome.contains("AssistantTab.entries.forEach"))
        assertTrue("The dropdown trigger must remain accessible", chrome.contains("assistant-destination-menu-trigger"))
        assertTrue("The navigation chrome must not become a bottom LazyRow", !chrome.contains("LazyRow"))
    }

    @Test
    fun playerIdentityHighlightsTheActiveRoleUsingTheCurrentLanguage() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        val identity = screen.substringAfter("// Game identity is sourced")
            .substringBefore("// Le rôle et les priorités appartiennent au même suivi Coach.")
        assertTrue("The player name should have a stronger visual hierarchy", identity.contains("typography.headlineSmall") && identity.contains("FontWeight.Black"))
        assertTrue("The player card should show the selected role as a Nordic gold/ice chip", identity.contains("dashboardRoleLabel(playerRole, currentLang)") && identity.contains("Brush.horizontalGradient(listOf(dashboardGold, dashboardIce))"))
        assertTrue("The active role chip must retain its military icon", identity.contains("Icons.Outlined.MilitaryTech"))
    }

    @Test
    fun playerPowerIsThePrimaryNumericValueInTheIdentityCard() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        val identity = screen.substringAfter("// Game identity is sourced")
            .substringBefore("// Le rôle et les priorités appartiennent au même suivi Coach.")
        val power = identity.substringAfter("currentPower?.let")
        assertTrue("Power should have a larger dedicated military medallion", power.contains("modifier = Modifier.size(26.dp)"))
        assertTrue("The active profile power value should dominate its label", power.contains("typography.headlineMedium") && power.contains("power.puissanceTotaleTexte"))
        assertTrue("Power uncertainty must remain explicitly visible", power.contains("if (power.incertain)"))
    }

    @Test
    fun coachHeaderUsesTheWolfMedallionAndRoleDescriptionHasReadableContrast() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        val coach = screen.substringAfter("// Le rôle et les priorités appartiennent au même suivi Coach.")
            .substringBefore("// Résumé du profil")
        assertTrue("The Coach heading should use the seasonal wolf medallion", coach.contains(".size(44.dp)") && coach.contains("SeasonalLauncherIcon.drawableForMonth(currentMonth)") && coach.contains("Brush.sweepGradient"))
        assertTrue("The selected role description must use explicit high-contrast text", coach.contains("dashboardRoleDescription(playerRole, currentLang)") && coach.contains("Color(0xFFD8E9F8)"))
        assertTrue("Coach heading must remain a direct action to Coach resources", coach.contains("clickable(onClick = onOpenCoachResources"))
    }

    @Test
    fun shortcutAccentsMeetWcagAaForIconsAgainstDashboardPanels() {
        val panel = 0xFF103456.toInt()
        val accents = (0..7).map(::dashboardShortcutAccentArgb)
        accents.forEach { accent ->
            val ratio = contrastRatio(accent.toInt(), panel)
            assertTrue("Shortcut accent must retain at least 4.5:1 contrast: $ratio", ratio >= 4.5)
        }
    }

    private fun contrastRatio(first: Int, second: Int): Double {
        fun channel(value: Int): Double {
            val normalized = value / 255.0
            return if (normalized <= 0.04045) normalized / 12.92
            else Math.pow((normalized + 0.055) / 1.055, 2.4)
        }
        fun luminance(color: Int): Double {
            val red = channel((color shr 16) and 0xFF)
            val green = channel((color shr 8) and 0xFF)
            val blue = channel(color and 0xFF)
            return 0.2126 * red + 0.7152 * green + 0.0722 * blue
        }
        val lighter = maxOf(luminance(first), luminance(second))
        val darker = minOf(luminance(first), luminance(second))
        return (lighter + 0.05) / (darker + 0.05)
    }

    @Test
    fun shortcutDescriptionsCanUseThreeLinesForLongTranslations() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        val card = screen.substringAfter("private fun DashboardShortcutCard(")
        val description = card.substringAfter("Text(\n                description,").substringBefore("\n            )")
        assertTrue("Long localized shortcut descriptions must have room for three lines", description.contains("maxLines = 3"))
        assertTrue("Visible text must still truncate safely instead of overflowing", description.contains("overflow = TextOverflow.Ellipsis"))
        assertTrue("The complete translated title and description must remain available to screen readers", card.contains("dashboardShortcutAccessibilityLabel(title, description)"))
    }

    @Test
    fun dashboardStatsUseAdaptiveColumnsAcrossPhoneAndTabletWidths() {
        assertEquals(2, dashboardStatColumnCount(360))
        assertEquals(2, dashboardStatColumnCount(600))
        assertEquals(2, dashboardStatColumnCount(719))
        assertEquals(3, dashboardStatColumnCount(720))
        assertEquals(3, dashboardStatColumnCount(1079))
        assertEquals(3, dashboardStatColumnCount(1080))
        assertEquals(3, dashboardStatColumnCount(1200))
    }

    @Test
    fun overviewStatsExposeCombinedAccessibleLabelsAndBoundVisibleTitles() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        val overview = screen.substringAfter("// Vue d'ensemble")
            .substringBefore("// Les raccourcis restent visibles")
        assertTrue("Each overview card must merge its title and value into one screen-reader label", overview.contains("Modifier.weight(1f).semantics(mergeDescendants = true)") && overview.contains("dashboardStatAccessibilityLabel(stat.title, stat.value)"))
        assertTrue("Visible statistic titles must wrap to two lines and truncate safely", overview.contains("maxLines = 2") && overview.contains("overflow = TextOverflow.Ellipsis"))
        assertTrue("Decorative statistic icons must not duplicate spoken content", overview.contains("Icon(stat.icon, contentDescription = null"))
    }

    @Test
    fun playerIdentityCardUsesCompactMascotAndReducedVerticalSpacing() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        val identity = screen.substringAfter("// Game identity is sourced")
            .substringBefore("// Le rôle et les priorités appartiennent au même suivi Coach.")
        assertTrue("The player identity mascot should be compact at 48dp", identity.contains(".size(48.dp)"))
        assertTrue("The identity card should use compact horizontal and vertical padding", identity.contains(".padding(horizontal = 10.dp, vertical = 6.dp)"))
        assertTrue("The player identity metadata should remain grouped with tighter spacing", identity.contains("verticalArrangement = Arrangement.spacedBy(5.dp)"))
    }

    @Test
    fun partialPlayerIdentityDoesNotRenderAnEmptyPlayerName() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        val identity = screen.substringAfter("// Game identity is sourced")
            .substringBefore("// Le rôle et les priorités appartiennent au même suivi Coach.")
        assertTrue("The identity card should remain available when any profile identity field exists", identity.contains("displayedPlayerName.isNotBlank() || server.isNotBlank() || allianceName.isNotBlank()"))
        assertTrue("A missing player name must not leave an empty title in the identity card", identity.contains("if (displayedPlayerName.isNotBlank())"))
        assertTrue("The player panel must use the seasonal app wolf mascot instead of a fabricated avatar", identity.contains("SeasonalLauncherIcon.drawableForMonth(currentMonth)"))
        assertTrue("Long player names must remain safely truncated within the two-line identity title", identity.contains("maxLines = 2") && identity.contains("overflow = TextOverflow.Ellipsis"))
    }

    @Test
    fun coachPriorityRowsExposeBuildingLevelsAndReviewStatusAsOneAccessibleItem() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        val coach = screen.substringAfter("// Le rôle et les priorités appartiennent au même suivi Coach.")
            .substringBefore("// Résumé du profil")
        val priority = coach.substringAfter("coachSuggestions.take(3).forEach")
            .substringBefore("Ouvrir le Coach pour les détails et la validation")
        assertTrue("A priority row should be exposed as one TalkBack item", priority.contains("Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}"))
        assertTrue("Building and current/target levels must remain in the spoken label", priority.contains("building + \" · \" + suggestion.currentLevel + \" → \" + suggestion.targetLevel"))
        assertTrue("Unconfirmed levels must carry a visible review status", priority.contains("if (!suggestion.levelConfirmed)") && priority.contains("À vérifier"))
        assertTrue("Decorative flag icon must not be announced separately", priority.contains("Icon(Icons.Outlined.Flag, contentDescription = null"))
    }

    @Test
    fun unknownCoachBuildingIdsUseLocalizedFallbackInsteadOfTechnicalKeys() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        val coach = screen.substringAfter("// Le rôle et les priorités appartiennent au même suivi Coach.")
            .substringBefore("// Résumé du profil")
        assertTrue("Unknown building IDs must not leak technical identifiers into the dashboard", coach.contains("else -> dashboardText(currentLang, \"Bâtiment\", \"Building\", \"Gebäude\", \"Bina\", \"Здание\", \"建筑\", \"Edificio\")"))
        assertTrue("Known building IDs must retain their localized labels", coach.contains("\"warden_office\"") && coach.contains("\"lab\""))
    }

    @Test
    fun nonTabletWidthsKeepCompactTwoColumnLayout() {
        assertEquals(2, dashboardShortcutColumnCount(0))
        assertEquals(2, dashboardShortcutColumnCount(320))
        assertEquals(2, dashboardStatColumnCount(0))
        assertEquals(2, dashboardStatColumnCount(320))
    }

    @Test
    fun tabletBreakpointIsConsistentForShortcutsAndStats() {
        assertEquals(2, dashboardShortcutColumnCount(719))
        assertEquals(3, dashboardShortcutColumnCount(720))
        assertEquals(2, dashboardStatColumnCount(719))
        assertEquals(3, dashboardStatColumnCount(720))
    }

    @Test
    fun pendingImportActionStacksOnlyOnNarrowScreens() {
        assertEquals(true, dashboardPendingImportsUseStackedLayout(320))
        assertEquals(true, dashboardPendingImportsUseStackedLayout(360))
        assertEquals(true, dashboardPendingImportsUseStackedLayout(419))
        assertEquals(false, dashboardPendingImportsUseStackedLayout(420))
        assertEquals(false, dashboardPendingImportsUseStackedLayout(600))
        assertEquals(false, dashboardPendingImportsUseStackedLayout(900))
    }

    @Test
    fun captureActionsStackOnlyOnNarrowScreens() {
        assertEquals(true, dashboardCaptureActionsUseStackedLayout(320))
        assertEquals(true, dashboardCaptureActionsUseStackedLayout(360))
        assertEquals(true, dashboardCaptureActionsUseStackedLayout(419))
        assertEquals(false, dashboardCaptureActionsUseStackedLayout(420))
        assertEquals(false, dashboardCaptureActionsUseStackedLayout(600))
        assertEquals(false, dashboardCaptureActionsUseStackedLayout(900))
    }


    @Test
    fun dashboardCoachPriorityLabelsCoverAllSevenSupportedLanguages() {
        assertEquals("Priorités du Coach", dashboardText(
            AppLanguage.FR, "Priorités du Coach", "Coach priorities", "Coach-Prioritäten",
            "Koç öncelikleri", "Приоритеты помощника", "教练优先事项", "Priorità del Coach"
        ))
        assertEquals("Coach priorities", dashboardText(
            AppLanguage.EN, "Priorités du Coach", "Coach priorities", "Coach-Prioritäten",
            "Koç öncelikleri", "Приоритеты помощника", "教练优先事项", "Priorità del Coach"
        ))
        assertEquals("Coach-Prioritäten", dashboardText(
            AppLanguage.DE, "Priorités du Coach", "Coach priorities", "Coach-Prioritäten",
            "Koç öncelikleri", "Приоритеты помощника", "教练优先事项", "Priorità del Coach"
        ))
        assertEquals("Koç öncelikleri", dashboardText(
            AppLanguage.TR, "Priorités du Coach", "Coach priorities", "Coach-Prioritäten",
            "Koç öncelikleri", "Приоритеты помощника", "教练优先事项", "Priorità del Coach"
        ))
        assertEquals("Приоритеты помощника", dashboardText(
            AppLanguage.RU, "Priorités du Coach", "Coach priorities", "Coach-Prioritäten",
            "Koç öncelikleri", "Приоритеты помощника", "教练优先事项", "Priorità del Coach"
        ))
        assertEquals("教练优先事项", dashboardText(
            AppLanguage.ZH, "Priorités du Coach", "Coach priorities", "Coach-Prioritäten",
            "Koç öncelikleri", "Приоритеты помощника", "教练优先事项", "Priorità del Coach"
        ))
        assertEquals("Priorità del Coach", dashboardText(
            AppLanguage.IT, "Priorités du Coach", "Coach priorities", "Coach-Prioritäten",
            "Koç öncelikleri", "Приоритеты помощника", "教练优先事项", "Priorità del Coach"
        ))
    }

    @Test
    fun playerRoleIsGroupedWithCoachObjectivesInOneTrackingCard() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }
            .take(6)
        val screen = roots.map {
            java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt")
        }.firstOrNull { it.isFile }?.readText()
            ?: error("Cannot locate DashboardScreen.kt")
        val tracking = screen.substringAfter("// Le rôle et les priorités appartiennent au même suivi Coach.")
            .substringBefore("// Résumé du profil")
        assertTrue("Role selection and goals must share the Coach tracking card", tracking.contains("Suivi du Coach") && tracking.contains("Rôle du joueur") && tracking.contains("Objectifs et priorités"))
        assertTrue("All five player roles must remain selectable", tracking.contains("PlayerRole.entries.chunked(2)") && tracking.contains("onClick = { onSelectRole(role) }"))
        assertTrue("Coach objective suggestions must remain in the same card", tracking.contains("coachSuggestions.take(3)"))
        val objectives = tracking.substringAfter("if (coachSuggestions.isEmpty())")
        assertTrue("Long Coach objective labels must wrap to at most two lines", objectives.contains("suggestion.targetLevel") && objectives.contains("maxLines = 2") && objectives.contains("overflow = TextOverflow.Ellipsis"))
        assertTrue("Review status must stay on one truncated line", objectives.contains("Da verificare") && objectives.contains("maxLines = 1") && objectives.contains("overflow = TextOverflow.Ellipsis"))
        assertTrue("Review status must have a bounded width so translated labels cannot squeeze the objective", objectives.contains("Modifier.widthIn(max = 76.dp)") && objectives.contains("textAlign = TextAlign.End"))
        assertTrue("Coach tracking header must expose a 48dp accessible button target", tracking.contains("heightIn(min = 48.dp)") && tracking.contains("role = Role.Button"))
    }

    @Test
    fun dashboardCoachObjectivesCanBeSuppliedByAnIsolatedPreviewFixture() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }
            .take(6)
        val screen = roots.map {
            java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt")
        }.firstOrNull { it.isFile }?.readText()
            ?: error("Cannot locate DashboardScreen.kt")
        assertTrue("Dashboard must expose an injectable Coach objectives loader", screen.contains("coachObjectivesLoader: suspend (android.content.Context, String) -> List<ProgressionObjectiveSuggestion>"))
        assertTrue("Dashboard must use the injected loader instead of reading the profile directly", screen.contains("coachSuggestions = coachObjectivesLoader(context, profileId)"))
        assertTrue("Production must retain the real active-profile loader as its default", screen.contains("suggestNextBuildingObjectives(ProgressionProfileMigration.load(appContext, activeProfileId))"))
    }

    @Test
    fun coachObjectivesReloadWheneverDashboardReturnsToForeground() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }
            .take(6)
        val screen = roots.map {
            java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt")
        }.firstOrNull { it.isFile }?.readText()
            ?: error("Cannot locate DashboardScreen.kt")
        assertTrue("Coach progression must be observed while the dashboard is resumed", screen.contains("repeatOnLifecycle(Lifecycle.State.RESUMED)"))
        assertTrue("Coach progression must use the injectable loader for the active profile", screen.contains("coachObjectivesLoader(context, profileId)"))
        assertTrue("The default loader must still read the active profile progression", screen.contains("ProgressionProfileMigration.load(appContext, activeProfileId)"))
        assertTrue("Lifecycle owner changes must restart the Coach refresh effect", screen.contains("LaunchedEffect(context, lifecycleOwner, profileId)"))
    }

    @Test
    fun prisonBannerAppearsBeforePlayerIdentityAndCoachOnDashboard() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }
            .take(6)
        val screen = roots.map {
            java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt")
        }.firstOrNull { it.isFile }?.readText()
            ?: error("Cannot locate DashboardScreen.kt")
        val banner = screen.indexOf("val bannerHeight = (dashboardBannerHeightDp")
        val player = screen.indexOf("// Game identity is sourced")
        val coach = screen.indexOf("dashboardCoachTitle(")
        assertTrue("Prison banner must be present", banner >= 0)
        val bannerLayout = screen.substringAfter("val bannerHeight = (dashboardBannerHeightDp").substringBefore("// Game identity is sourced")
        assertTrue("Prison banner must adapt its height to available width", screen.contains("dashboardBannerHeightDp(maxWidth.value.toInt())"))
        assertTrue("Prison banner artwork must remain unobstructed by a title overlay", !bannerLayout.contains("dashboardBannerTitle(currentLang)"))
        assertTrue("Prison banner must retain only a subtle image tint", bannerLayout.contains("Color.Black.copy(alpha = 0.06f)") && bannerLayout.contains("Color.Black.copy(alpha = 0.18f)"))
        assertTrue("Prison banner artwork must crop within rounded bounds", bannerLayout.contains("contentScale = ContentScale.Crop") && bannerLayout.contains(".clip(RoundedCornerShape(22.dp))"))
        assertTrue("Player identity must be present", player >= 0)
        assertTrue("Coach card must be present", coach >= 0)
        assertTrue("Prison banner should lead the dashboard content", banner < player)
        assertTrue("Player identity should precede the Coach card", player < coach)
        assertTrue("Capture history must not be a dashboard shortcut", !screen.contains("Retrouver les captures analysées"))
        assertTrue("Capture history must not be a dashboard statistic", !screen.contains("analysesCount"))
    }


    @Test
    fun localizedCaptureActionsShareWidthAndAllowWrappedLabels() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }
            .take(6)
        val screen = roots.map {
            java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt")
        }.firstOrNull { it.isFile }?.readText()
            ?: error("Cannot locate DashboardScreen.kt")
        val captureActions = screen.substringAfter("val narrowActions = dashboardCaptureActionsUseStackedLayout(maxWidth.value.toInt())")
            .substringBefore("if (isGameForeground)")
        assertEquals("Both localized actions must share the available row width", 2, Regex("modifier = Modifier.weight\\(1f\\)").findAll(captureActions).count())
        assertTrue("Long translated action labels must wrap to two lines", captureActions.contains("maxLines = 2"))
        assertTrue("Action labels must remain centered when wrapped", captureActions.contains("textAlign = TextAlign.Center"))
    }


    @Test
    fun powerSummaryReservesSpaceForVerificationChipOnNarrowScreens() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }
            .take(6)
        val screen = roots.map {
            java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt")
        }.firstOrNull { it.isFile }?.readText()
            ?: error("Cannot locate DashboardScreen.kt")
        val powerSummary = screen.substringAfter("// Résumé du profil")
            .substringBefore("// Vue d'ensemble")
        assertTrue("Power details must take only the remaining row width", powerSummary.contains("modifier = Modifier.weight(1f)"))
        assertTrue("Long power values must not force the card wider", powerSummary.contains("maxLines = 1") && powerSummary.contains("overflow = TextOverflow.Ellipsis"))
        assertTrue("Prison/HQ details must wrap or truncate safely", powerSummary.contains("maxLines = 2"))
    }


    @Test
    fun activePlayerIdentityKeepsServerAllianceAndRankInsideAvailableWidth() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }
            .take(6)
        val screen = roots.map {
            java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt")
        }.firstOrNull { it.isFile }?.readText()
            ?: error("Cannot locate DashboardScreen.kt")
        val identity = screen.substringAfter("// Game identity is sourced")
            .substringBefore("// Le rôle et les priorités")
        assertTrue("Server and rank must share a full-width metadata row", identity.contains("modifier = Modifier.fillMaxWidth(),") && identity.contains("horizontalArrangement = Arrangement.spacedBy(8.dp)"))
        assertTrue("Server label must have a bounded flexible width", identity.contains("modifier = Modifier.weight(1.4f)"))
        assertTrue("Rank label must remain independently visible beside the server", identity.contains("modifier = Modifier.weight(0.6f)"))
        assertTrue("Alliance must receive its own full-width row", identity.contains("modifier = Modifier.fillMaxWidth(),") && identity.contains("allianceName.isNotBlank()"))
        assertTrue("Alliance label must wrap to two lines instead of being squeezed", identity.contains("allianceName,") && identity.contains("maxLines = 2") && identity.contains("overflow = TextOverflow.Ellipsis"))
        assertTrue("Server and rank labels must truncate safely", identity.contains("maxLines = 1") && identity.contains("overflow = TextOverflow.Ellipsis"))
    }


    @Test
    fun dashboardShortcutAndStatLabelsUseVisibleTruncation() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }
            .take(6)
        val screen = roots.map {
            java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt")
        }.firstOrNull { it.isFile }?.readText()
            ?: error("Cannot locate DashboardScreen.kt")
        val shortcutCard = screen.substringAfter("private fun DashboardShortcutCard(")
        assertTrue("Shortcut title must show truncation when translated text is too long", shortcutCard.contains("maxLines = 2") && shortcutCard.contains("overflow = TextOverflow.Ellipsis"))
        val stats = screen.substringAfter("// Vue d'ensemble")
            .substringBefore("// Les raccourcis restent visibles")
        assertTrue("Overview stat labels must truncate cleanly", stats.contains("overflow = TextOverflow.Ellipsis"))
    }


    @Test
    fun monitoringActionUsesFullAvailableWidthAndWrapsTranslatedLabels() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }
            .take(6)
        val screen = roots.map {
            java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt")
        }.firstOrNull { it.isFile }?.readText()
            ?: error("Cannot locate DashboardScreen.kt")
        val monitoring = screen.substringAfter("val narrowActions = dashboardCaptureActionsUseStackedLayout")
            .substringBefore("if (isGameForeground)")
        assertTrue("Wide monitoring row must occupy the card width", monitoring.contains("Row(") && monitoring.contains("modifier = Modifier.fillMaxWidth()") && monitoring.contains("horizontalArrangement = Arrangement.spacedBy(8.dp)"))
        assertTrue("Start monitoring action must share the available row width", monitoring.contains("enabled = hasUsagePermission") && monitoring.contains("modifier = Modifier.weight(1f)"))
        assertTrue("Stop monitoring action must share the available row width", monitoring.contains("onClick = onStopMonitoring") && monitoring.contains("modifier = Modifier.weight(1f)"))
        assertTrue("Translated monitoring labels must wrap to two lines", monitoring.contains("maxLines = 2") && monitoring.contains("overflow = TextOverflow.Ellipsis"))
    }


    @Test
    fun dashboardIdentityFallsBackToLocalProfileNameWhenGameNameIsBlank() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }
            .take(6)
        val screen = roots.map {
            java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt")
        }.firstOrNull { it.isFile }?.readText()
            ?: error("Cannot locate DashboardScreen.kt")
        val identity = screen.substringAfter("// Game identity is sourced")
            .substringBefore("// Le rôle et les priorités")
        assertTrue("Local profile name must be the fallback identity", screen.contains("val displayedPlayerName = playerName.ifBlank { profileName }"))
        assertTrue("Identity card must appear when only the local profile name is available", identity.contains("if (displayedPlayerName.isNotBlank() || server.isNotBlank() || allianceName.isNotBlank())"))
        assertTrue("The player panel must use the seasonal app wolf mascot instead of a fabricated avatar", identity.contains("SeasonalLauncherIcon.drawableForMonth(currentMonth)"))
        assertTrue("Identity title must use the displayed fallback name", identity.contains("displayedPlayerName,"))
    }


    @Test
    fun dashboardCaptureLabelsWrapSafelyAcrossNarrowAndWideLayouts() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }
            .take(6)
        val screen = roots.map {
            java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt")
        }.firstOrNull { it.isFile }?.readText()
            ?: error("Cannot locate DashboardScreen.kt")
        val capture = screen.substringAfter("// Carte capture & autorisations")
        val actionLayouts = capture.split("if (dashboardCaptureActionsUseStackedLayout")
        assertTrue("Capture action layout branches must exist", actionLayouts.size >= 2)
        val narrow = actionLayouts[1].substringBefore("} else {")
        val wide = actionLayouts[1].substringAfter("} else {")
            .substringBefore("if (isGameForeground)")
        assertTrue("Narrow screen-analysis label must wrap", narrow.contains("dashboardAnalyzeScreenLabel(currentLang)") && narrow.contains("maxLines = 2"))
        assertTrue("Narrow image-import label must wrap", narrow.contains("dashboardImportImageLabel(currentLang)") && narrow.contains("maxLines = 2"))
        assertTrue("Wide screen-analysis label must truncate safely", wide.contains("dashboardAnalyzeScreenLabel(currentLang)") && wide.contains("overflow = TextOverflow.Ellipsis"))
        assertTrue("Wide image-import label must truncate safely", wide.contains("dashboardImportImageLabel(currentLang)") && wide.contains("overflow = TextOverflow.Ellipsis"))
        assertTrue("Permission action must use available width and wrap", capture.contains("onClick = onOpenUsageSettings,") && capture.contains("modifier = Modifier.fillMaxWidth()") && capture.contains("maxLines = 2"))
        assertTrue("Pending-import label must be bounded", capture.contains("dashboardPendingImportsLabel(currentLang, pendingImportsCount)") && capture.contains("maxLines = 2"))
        assertTrue("Stacked pending-import action label must stay on one line", capture.contains("Text(analyzeLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)"))
    }

    @Test
    fun captureSetupHeadingSharesWidthWithSettingsControlSafely() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }
            .take(6)
        val screen = roots.map {
            java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt")
        }.firstOrNull { it.isFile }?.readText()
            ?: error("Cannot locate DashboardScreen.kt")
        val capture = screen.substringAfter("// Carte capture & autorisations")
        val heading = capture.substringAfter("dashboardCaptureSetupTitle(currentLang")
            .substringBefore("if (allPermissionsGranted)")
        assertTrue("Capture heading must share horizontal space with the settings icon", heading.contains("Modifier.weight(1f)"))
        assertTrue("Localized capture heading must be limited to two lines", heading.contains("maxLines = 2"))
        assertTrue("Long capture heading must truncate instead of pushing out settings", heading.contains("overflow = TextOverflow.Ellipsis"))
    }


    @Test
    fun dashboardBrandTitleTruncatesWithinItsWeightedHeaderColumn() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }
            .take(6)
        val screen = roots.map {
            java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt")
        }.firstOrNull { it.isFile }?.readText()
            ?: error("Cannot locate DashboardScreen.kt")
        val header = screen.substringAfter("Text(\"LAND OF JAIL\"")
            .substringBefore("Text(\"ASSISTANT\"")
        assertTrue("Brand title must stay on one line and visibly truncate", header.contains("maxLines = 1") && header.contains("overflow = TextOverflow.Ellipsis"))
        assertTrue("Brand title must remain inside the flexible header column", screen.contains("Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp))"))
    }

    @Test
    fun dashboardKeepsThePrisonBannerResponsiveAndCoachMascotCompactAndAllianceLinked() {
        assertEquals(112, dashboardBannerHeightDp(360))
        assertEquals(112, dashboardBannerHeightDp(600))
        assertEquals(144, dashboardBannerHeightDp(900))
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        assertTrue("Coach mascot must remain compact instead of dominating the dashboard", screen.contains("modifier = Modifier.padding(3.dp).size(34.dp)"))
        assertTrue("Coach title must use the active profile alliance", screen.contains("dashboardCoachTitle(allianceName"))
        assertTrue("Prison banner must use its responsive height helper", screen.contains("dashboardBannerHeightDp(maxWidth.value.toInt())"))
    }

    @Test
    fun brighterDashboardPaletteKeepsTheModernBlueSurfacesAndSeasonalGradient() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        assertTrue(screen.contains("Color(0xFF06172B)"))
        assertTrue(screen.contains("Color(0xFF0D2B49)"))
        assertTrue(screen.contains("Color(0xFF17466F)"))
        assertTrue(screen.contains("Color(0xFF0A3156), dashboardNavy, Color(0xFF123F66)"))
        assertTrue("Seasonal accents must still drive the dashboard palette", screen.contains("seasonalAccentArgbForMonth") && screen.contains("seasonalSecondaryArgbForMonth"))
    }


    @Test
    fun wideTabletPanelGapIsResponsive() {
        val screen = java.io.File("src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt").readText()
        assertTrue("The panel gap should expand on wide tablet layouts", screen.contains("val panelGap = if (maxWidth >= 1080.dp) 18.dp else 12.dp"))
        assertTrue("Both panels should use the same adaptive gap", screen.contains("horizontalArrangement = Arrangement.spacedBy(panelGap)"))
    }

    @Test
    fun resourceAndEventPanelsStackUntilThereIsEnoughTabletWidth() {
        assertEquals(false, dashboardResourceEventSideBySide(600))
        assertEquals(false, dashboardResourceEventSideBySide(839))
        assertEquals(false, dashboardResourceEventSideBySide(840))
        assertEquals(false, dashboardResourceEventSideBySide(959))
        assertEquals(true, dashboardResourceEventSideBySide(960))
        assertEquals(true, dashboardResourceEventSideBySide(1200))
    }

    @Test
    fun resourcesAndEventsShareAdaptivePanelWithoutMergingResourceOrigins() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        val panels = screen.substringAfter("// Resource origins stay distinct")
            .substringBefore("// Les raccourcis restent visibles")
        assertTrue("Wide layouts must place resource and event panels side by side only when they have enough room", panels.contains("dashboardResourceEventSideBySide(maxWidth.value.toInt())") && panels.contains("ResourcePanel(Modifier.weight(1.15f))") && panels.contains("EventPanel(Modifier.weight(0.85f))"))
        assertTrue("Narrow layouts must stack both panels without horizontal compression", panels.contains("ResourcePanel(Modifier.fillMaxWidth())") && panels.contains("EventPanel(Modifier.fillMaxWidth())"))
        assertTrue("Bag, game-bar and unknown resources must remain separate", panels.contains("it.origin == ResourceOrigin.BAG") && panels.contains("it.origin == ResourceOrigin.MAIN_DISPLAY") && panels.contains("it.origin == ResourceOrigin.UNKNOWN"))
        listOf("GORILLA_LEGION", "TRIAL_CAGE", "TURMOIL_SURGE").forEach { mode ->
            assertTrue("The $mode event entry must remain available", panels.contains("AdviceMode.$mode"))
        }
        assertTrue("The event panel must retain the existing navigation callback", panels.contains("onOpenEventMode(mode)"))
    }


    @Test
    fun playerAndCoachPanelsUseLayeredNordicFrames() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        assertTrue("Player panel should use a sculpted sweep-gradient gold and ice frame", screen.contains("Brush.sweepGradient(listOf(Color(0xFFFFF0C4), dashboardGold, dashboardIce"))
        assertTrue("Player and Coach surfaces should include an inner light-catching frame", screen.contains("Color(0x66FFFFFF), Color(0x223DAEFF), Color(0x665B9CC6)"))
        assertTrue("Coach card should use a layered blue gradient", screen.contains("Brush.linearGradient(listOf(Color(0xFF225D88), Color(0xFF10395F), Color(0xFF071B30)))"))
    }


    @Test
    fun overviewStatsUseRaisedBlueTilesAndCircularIceGoldMedallions() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        val overview = screen.substringAfter("// Vue d'ensemble")
            .substringBefore("// Les raccourcis restent visibles")
        assertTrue("Stat tiles should use a layered blue surface", overview.contains("Brush.linearGradient(listOf(Color(0xFF245F8B), Color(0xFF123D64), Color(0xFF092744)))"))
        assertTrue("Stat icons should sit in raised circular medallions", overview.contains(".size(42.dp)") && overview.contains("Brush.radialGradient(listOf(Color(0xFF568DB4), Color(0xFF17466F), Color(0xFF071B30)))"))
        assertTrue("Gold and ice trim should remain visible", overview.contains("Brush.sweepGradient(listOf(Color(0xFFFFE6A3), dashboardGold, dashboardIce, dashboardGold))"))
    }


    @Test
    fun quickAccessCardsUseCircularMedallionsAndInsetBlueFrames() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        val shortcuts = screen.substringAfter("private fun DashboardShortcutCard(")
        assertTrue("Quick-access icons should use circular medallions", shortcuts.contains(".size(42.dp)") && shortcuts.contains("Brush.radialGradient(listOf(accentColor.copy(alpha = 0.72f)"))
        assertTrue("Quick-access cards should use a layered blue surface", shortcuts.contains("Brush.linearGradient(listOf(Color(0xFF17466F), Color(0xFF0D3154), Color(0xFF071B30)))"))
        assertTrue("Quick-access destinations must remain clickable", shortcuts.contains(".clickable(onClick = onClick, role = Role.Button)"))
    }


    @Test
    fun resourceAndEventPanelsUseInsetFramesAndDistinctMedallionHeaders() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        val resources = screen.substringAfter("fun ResourcePanel(").substringBefore("fun EventPanel(")
        val events = screen.substringAfter("fun EventPanel(").substringBefore("BoxWithConstraints(Modifier.fillMaxWidth())")
        assertTrue("Resource panel should have an inset layered blue frame", resources.contains("Color(0xFF17466F), Color(0xFF0B2B49), Color(0xFF071B30)"))
        assertTrue("Resource panel should have its own inventory medallion", resources.contains("Icons.Outlined.Inventory2") && resources.contains(".size(38.dp)"))
        assertTrue("Event panel should have an inset layered blue frame", events.contains("Color(0xFF17466F), Color(0xFF0B2B49), Color(0xFF071B30)"))
        assertTrue("Event panel should have a distinct event medallion", events.contains("Icons.Outlined.Event") && events.contains(".size(38.dp)"))
        assertTrue("Bag and main-display resource provenance must stay separate", resources.contains("Ressource dans le sac") && resources.contains("Ressource hors sac"))
    }


    @Test
    fun resourceEmptyStatesAreExplicitAndEventRowsHaveInsetSurfaces() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        val resources = screen.substringAfter("fun ResourcePanel(").substringBefore("fun EventPanel(")
        val events = screen.substringAfter("fun EventPanel(").substringBefore("BoxWithConstraints(Modifier.fillMaxWidth())")
        assertTrue("Empty resource state should remain explicit rather than imply zero", resources.contains("Aucune quantité du Sac capturée") && resources.contains("Icons.Outlined.Info"))
        assertTrue("Empty resource state should have a distinct inset surface", resources.contains("Color(0xFF071B30).copy(alpha = 0.72f)"))
        assertTrue("Event shortcuts should use a raised inner gradient surface", events.contains("Color(0xFF245F8B).copy(alpha = 0.62f)") && events.contains("RoundedCornerShape(14.dp)"))
    }

    @Test
    fun resourceOriginLabelsUseClearResourceWording() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        val resources = screen.substringAfter("fun ResourcePanel(").substringBefore("fun EventPanel(")
        assertTrue("Bag resources should be named explicitly as resources in the bag", resources.contains("Ressource dans le sac"))
        assertTrue("HUD resources should be named explicitly as resources outside the bag", resources.contains("Ressource hors sac"))
        assertTrue("The three provenance filters must remain independent", resources.contains("ResourceOrigin.BAG") && resources.contains("ResourceOrigin.MAIN_DISPLAY") && resources.contains("ResourceOrigin.UNKNOWN"))
    }

    @Test
    fun resourceOriginsHaveSeparateSourceMedallionsAndRaisedCountPills() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        val resources = screen.substringAfter("fun ResourcePanel(").substringBefore("fun EventPanel(")
        assertTrue("Resource groups must receive a visible source marker", resources.contains("fun ResourceGroup(title: String, sourceMark: String"))
        assertTrue("Bag and HUD groups must keep different source marks", resources.contains("\"SAC\"") && resources.contains("\"HUD\""))
        assertTrue("Unclassified resources must keep their own question-mark marker", resources.contains("\"?\",") && resources.contains("unknownResources"))
        assertTrue("Each origin header should use a raised medallion and outlined count pill", resources.contains(".size(30.dp).shadow(3.dp, CircleShape)") && resources.contains("RoundedCornerShape(8.dp)") && resources.contains("dashboardGold.copy(alpha = 0.62f)"))
        assertTrue("The actual resource origins must remain filtered independently", resources.contains("it.origin == ResourceOrigin.BAG") && resources.contains("it.origin == ResourceOrigin.MAIN_DISPLAY") && resources.contains("it.origin == ResourceOrigin.UNKNOWN"))
    }

    @Test
    fun playerPowerIsPresentedAsASeparateLayeredBlueGoldMedallionPanel() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        val power = screen.substringAfter("// La puissance appartient à l'identité du joueur")
            .substringBefore("// Le rôle et les priorités appartiennent au même suivi Coach.")
        assertTrue("Power must remain tied to the active profile and be absent when no metric exists", power.contains("currentPower?.let { power }"))
        assertTrue("Power needs a distinct blue-to-bronze layered surface", power.contains("Color(0xFF705022), Color(0xFF254D68), Color(0xFF0B2A46)"))
        assertTrue("Power frame should keep a raised ice and gold outline", power.contains("1.5.dp") && power.contains("Color(0xFFFFE6A3)") && power.contains("dashboardIce"))
        assertTrue("The real power value and uncertainty warning must remain unchanged", power.contains("power.puissanceTotaleTexte") && power.contains("power.incertain") && power.contains("À vérifier"))
        assertTrue("Optional prison or HQ level must remain sourced from the metric", power.contains("power.niveauPrisonOuQG"))
    }

    @Test
    fun topBrandAndAllianceIdentityUseLayeredNordicFrames() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        val header = screen.substringAfter("Text(\"LAND OF JAIL\"").substringBefore("item {\n            BoxWithConstraints")
        assertTrue("The top brand header should have an inset ice and gold highlight", header.contains("dashboardIce.copy(alpha = 0.32f)") && header.contains("dashboardGold.copy(alpha = 0.38f)"))
        assertTrue("The wolf emblem should be more prominent in the brand header", header.contains(".size(58.dp)") && header.contains("shadow(9.dp, CircleShape)"))
        assertTrue("Alliance and rank should remain dynamic and use a raised shield pill", header.contains("allianceName.trim()") && header.contains("allianceRank.trim()") && header.contains("Icons.Outlined.Shield") && header.contains("RoundedCornerShape(10.dp)"))
        assertTrue("Settings access must remain present", header.contains("onOpenSettings"))
    }

    @Test
    fun eventShortcutsHaveStrongerRaisedNordicHierarchyWithoutChangingActions() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        val events = screen.substringAfter("fun EventPanel(").substringBefore("BoxWithConstraints(Modifier.fillMaxWidth())")
        assertTrue("Event shortcuts should have a taller tactile surface", events.contains("heightIn(min = 72.dp)") && events.contains("shadow(6.dp, RoundedCornerShape(16.dp))"))
        assertTrue("Event medallions should be larger and more raised", events.contains(".size(52.dp)") && events.contains("shadow(7.dp, CircleShape)"))
        assertTrue("Event frames should retain the brighter Nordic gold and ice trim", events.contains("Color(0xFFFFF0C4)") && events.contains("dashboardGold, dashboardIce, dashboardGold"))
        assertTrue("All three event actions must remain connected", events.contains("onOpenEventMode(mode)") && events.contains("GORILLA_LEGION") && events.contains("TRIAL_CAGE") && events.contains("TURMOIL_SURGE"))
    }

    @Test
    fun coachObjectiveCountersUseDistinctLayeredIceAndGoldSurfaces() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        val coach = screen.substringAfter("// Le rôle et les priorités appartiennent au même suivi Coach.")
            .substringBefore("// Résumé du profil")
        assertTrue("Confirmed objectives should use a layered ice-blue surface", coach.contains("Color(0xFF246B79), Color(0xFF123F52), Color(0xFF0A2B40)"))
        assertTrue("Review-needed objectives should use a separate bronze-gold surface", coach.contains("Color(0xFF705022), Color(0xFF493B22), Color(0xFF2C2B2A)"))
        assertTrue("Both counters should retain inset light-catching borders", coach.contains("dashboardIce.copy(alpha = 0.46f)") && coach.contains("dashboardGold.copy(alpha = 0.52f)"))
        assertTrue("Counts must still come from the loaded Coach suggestions", coach.contains("coachSuggestions.count { it.levelConfirmed }") && coach.contains("coachSuggestions.size - confirmedObjectives"))
    }

    @Test
    fun coachTrackingSummarizesConfirmedAndUnconfirmedObjectivesWithoutInventingProgress() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        val coach = screen.substringAfter("// Le rôle et les priorités appartiennent au même suivi Coach.")
            .substringBefore("// Résumé du profil")
        assertTrue("The summary must only appear when real suggestions exist", coach.contains("if (coachSuggestions.isNotEmpty())"))
        assertTrue("Confirmed count must derive from the existing confirmation flag", coach.contains("coachSuggestions.count { it.levelConfirmed }"))
        assertTrue("Review count must be the remaining suggestions", coach.contains("coachSuggestions.size - confirmedObjectives"))
        assertTrue("The summary must distinguish confirmed from review-needed objectives", coach.contains("CONFIRMÉS") && coach.contains("À VÉRIFIER"))
        assertTrue("The summary must not invent a percentage or progress bar", !coach.contains("confirmedObjectives.toFloat()") && !coach.contains("progress ="))
    }

    @Test
    fun coachCardHighlightsTheCurrentlySelectedPlayerRole() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        val coach = screen.substringAfter("// Le rôle et les priorités appartiennent au même suivi Coach.")
            .substringBefore("// Résumé du profil")
        assertTrue("The active role needs a dedicated visual surface", coach.contains("RÔLE ACTIF") && coach.contains("ACTIVE ROLE"))
        assertTrue("The highlighted role must reflect the selected role dynamically", coach.contains("dashboardRoleLabel(playerRole, currentLang)"))
        assertTrue("The existing role selection callbacks must remain available", coach.contains("onSelectRole(role)"))
        assertTrue("The active role treatment must retain Nordic blue and gold framing", coach.contains("Color(0xFF12395C)") && coach.contains("dashboardGold"))
    }

    @Test
    fun resourceOriginsUseDistinctRaisedColorTreatmentsWithoutMergingRecords() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        val group = screen.substringAfter("fun ResourceGroup(title: String")
            .substringBefore("ResourceGroup(\n                            dashboardText")
        assertTrue("Bag resources need their own ice-blue accent", group.contains("\"SAC\" -> Color(0xFF73DFFF)"))
        assertTrue("HUD resources need a separate gold accent", group.contains("\"HUD\" -> Color(0xFFFFC857)"))
        assertTrue("Unclassified resources need a visibly distinct accent", group.contains("else -> Color(0xFFB7A5FF)"))
        assertTrue("Every provenance panel should be raised and outlined", group.contains(".shadow(5.dp") && group.contains("originAccent.copy(alpha = 0.90f)"))
        assertTrue("The provenance-specific group rendering must not alter record filtering", screen.contains("resourceRecords.filter { it.origin == ResourceOrigin.BAG }") && screen.contains("resourceRecords.filter { it.origin == ResourceOrigin.MAIN_DISPLAY }") && screen.contains("resourceRecords.filter { it.origin == ResourceOrigin.UNKNOWN }"))
    }

    @Test
    fun eventShortcutsHaveModeSpecificNordicMedallionsAndKeepTheirActions() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        val events = screen.substringAfter("fun EventPanel(modifier: Modifier)")
            .substringBefore("ResourcePanel(")
        assertTrue("Gorilla, Cage and Turmoil need distinct accent colors", events.contains("AdviceMode.GORILLA_LEGION -> Color(0xFF73DFFF)") && events.contains("AdviceMode.TRIAL_CAGE -> Color(0xFFFFC857)") && events.contains("AdviceMode.TURMOIL_SURGE -> Color(0xFFFF987A)"))
        assertTrue("Event plaques must use their accent in the raised border and inner frame", events.contains("eventAccent, dashboardGold, eventAccent") && events.contains("eventAccent.copy(alpha = 0.54f)"))
        assertTrue("The original event navigation callback must remain intact", events.contains("onOpenEventMode(mode)"))
        assertTrue("All three event modes must remain present", events.contains("AdviceMode.GORILLA_LEGION") && events.contains("AdviceMode.TRIAL_CAGE") && events.contains("AdviceMode.TURMOIL_SURGE"))
    }

    @Test
    fun heroArtworkUsesFourMetalCornerClipsAndKeepsItsResponsiveFrame() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        val banner = screen.substringAfter("val bannerHeight = when")
            .substringBefore("// Game identity is sourced")
        assertTrue("The hero artwork must keep its responsive bounded height", banner.contains("bannerHeight.coerceIn(148.dp, 270.dp)"))
        assertTrue("The illustration must keep its existing wolf asset", banner.contains("R.drawable.wolf_dashboard_1200"))
        assertTrue("The Nordic frame needs four corner clips", banner.contains("Alignment.TopStart to true") && banner.contains("Alignment.TopEnd to true") && banner.contains("Alignment.BottomStart to false") && banner.contains("Alignment.BottomEnd to false"))
        assertTrue("The image must retain a subtle lower vignette for depth", banner.contains("Color(0x66051A2D)"))
    }

    @Test
    fun resourcePanelUsesASeparateMetalHeaderPlaqueAndIlluminatedTopRail() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        val resources = screen.substringAfter("fun ResourcePanel(modifier: Modifier)")
            .substringBefore("fun ResourceGroup(title: String")
        assertTrue("The resource panel needs a dedicated illuminated metal top rail", resources.contains("height(3.dp)") && resources.contains("Color(0xFFFFE6A3)"))
        assertTrue("The section heading must sit on its own raised plaque", resources.contains("shadow(4.dp, RoundedCornerShape(13.dp))") && resources.contains("RoundedCornerShape(13.dp)"))
        assertTrue("The existing resource heading and inventory icon must remain visible", resources.contains("dashboardText(currentLang, \"Ressources\"") && resources.contains("Icons.Outlined.Inventory2"))
        assertTrue("The provenance groups must remain independently rendered", screen.contains("resourceRecords.filter { it.origin == ResourceOrigin.BAG }") && screen.contains("resourceRecords.filter { it.origin == ResourceOrigin.MAIN_DISPLAY }"))
    }

    @Test
    fun eventPanelUsesTheSameRaisedMetalHeaderLanguageAsResources() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        val events = screen.substringAfter("fun EventPanel(modifier: Modifier)")
            .substringBefore("listOf(\n                        Triple(AdviceMode.GORILLA_LEGION")
        assertTrue("The event panel needs its own illuminated top rail", events.contains("height(3.dp)") && events.contains("Color(0xFFFFE6A3)"))
        assertTrue("The event heading must use a separate raised metallic plaque", events.contains("shadow(4.dp, RoundedCornerShape(13.dp))") && events.contains("Color(0xFF092541)"))
        assertTrue("The heading semantics and event icon must be preserved", events.contains("dashboard-events-heading") && events.contains("Icons.Outlined.Event"))
        assertTrue("The localized heading must remain unchanged", events.contains("Événements et préparation Coach"))
    }

    @Test
    fun coachTrackingCardUsesADeeperNordicFrameAndLargerWolfMedallion() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        val coach = screen.substringAfter("// Le rôle et les priorités appartiennent au même suivi Coach.")
            .substringBefore("item {\n            Card(Modifier.fillMaxWidth().shadow(4.dp")
        assertTrue("Coach card should have a deeper outer shadow", coach.contains(".shadow(11.dp, RoundedCornerShape(24.dp))") && coach.contains("defaultElevation = 18.dp"))
        assertTrue("Coach frame should use a thicker Nordic metal border", coach.contains("BorderStroke(2.5.dp"))
        assertTrue("Coach header should have its own illuminated top rail", coach.contains("Color(0xFFFFF0C2)") && coach.contains("height(3.dp)"))
        assertTrue("Coach wolf medallion should be larger and more raised", coach.contains(".size(52.dp)") && coach.contains(".shadow(10.dp, CircleShape)"))
        assertTrue("Coach navigation callback must remain intact", coach.contains("onClick = onOpenCoachResources"))
    }


    @Test
    fun resourceAndEventPanelsShareADeeperOuterFrameAndInsetBevel() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        val resourcePanel = screen.substringAfter("fun ResourcePanel(modifier: Modifier)")
            .substringBefore("fun EventPanel(modifier: Modifier)")
        val eventPanel = screen.substringAfter("fun EventPanel(modifier: Modifier)")
            .substringBefore("val dashboardWidth")
        assertTrue("Resource panel must use the deeper raised outer frame", resourcePanel.contains("defaultElevation = 14.dp") && resourcePanel.contains(".padding(13.dp)"))
        assertTrue("Event panel must share the same deeper raised outer frame", eventPanel.contains("defaultElevation = 14.dp") && eventPanel.contains(".padding(13.dp)"))
        assertTrue("Both panels retain their independent metallic borders", resourcePanel.contains("dashboardIce") && eventPanel.contains("dashboardGold"))
    }

    @Test
    fun heroBannerUsesAnInsetMetallicBevelWithoutReplacingArtwork() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        val banner = screen.substringAfter("wolf_dashboard_1200")
            .substringBefore("// Game identity is sourced")
        assertTrue("Hero artwork remains the banner background", banner.contains("ContentScale.Crop"))
        assertTrue("Banner receives a separate inset metallic bevel", banner.contains(".padding(5.dp)") && banner.contains("dashboardIce.copy(alpha = 0.88f)"))
        assertTrue("Corner metal clips remain present", banner.contains("Quatre agrafes métalliques"))
    }

    @Test
    fun playerProfilePanelHasAnInsetBevelAndKeepsDynamicIdentity() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        val profile = screen.substringAfter("Game identity is sourced")
            .substringBefore("// Le rôle et les priorités appartiennent")
        assertTrue("Player identity panel receives a second inset metallic edge", profile.contains("Chanfrein intérieur") && profile.contains(".padding(5.dp)") && profile.contains("dashboardIce.copy(alpha = 0.78f)"))
        assertTrue("Dynamic player, server and alliance values remain data-driven", profile.contains("displayedPlayerName") && profile.contains("SERVEUR $server") && profile.contains("allianceName"))
        assertTrue("Power remains sourced from the active profile", profile.contains("currentPower?.let"))
    }

    @Test
    fun coachPanelHasAnInsetMetallicBevelAndKeepsItsTrackingContent() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        val coach = screen.substringAfter("// Le rôle et les priorités appartiennent")
            .substringBefore("// Resource origins stay distinct")
        assertTrue("Coach card retains its raised outer frame", coach.contains("defaultElevation = 18.dp"))
        assertTrue("Coach card receives an inset metallic bevel", coach.contains("Chanfrein intérieur or/glace") && coach.contains("dashboardIce.copy(alpha = 0.72f)") && coach.contains(".padding(2.dp)"))
        assertTrue("Coach title action and data-driven objective counters remain", coach.contains("onOpenCoachResources") && coach.contains("coachSuggestions.count { it.levelConfirmed }"))
    }

    @Test
    fun dashboardBackdropKeepsAThreePointIceBlueAmbientLight() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        assertTrue("The dashboard backdrop should retain a lower ice-blue counter-light", screen.contains("Contre-lumière basse bleu glacier") && screen.contains("Alignment.BottomStart") && screen.contains("Color(0x333CBAFF)"))
        assertTrue("Ambient light remains behind the dashboard content", screen.indexOf("Contre-lumière basse bleu glacier") < screen.indexOf("LazyColumn("))
    }

    @Test
    fun quickAccessCardsUseMetalCornerRivetsWithoutChangingAccessibility() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        val shortcuts = screen.substringAfter("private fun DashboardShortcutCard(")
            .substringBefore("\\nprivate fun ")
        assertTrue("The forged shortcut plaque needs decorative corner rivets", shortcuts.contains("Rivets métalliques aux quatre angles") && shortcuts.contains("Color(0xFFFFF0C2)") && shortcuts.contains("size(5.dp)"))
        assertTrue("Corner details must not replace the accessible click target", shortcuts.contains("dashboardShortcutAccessibilityLabel(title, description)") && shortcuts.contains(".clickable(onClick = onClick, role = Role.Button)"))
    }

    @Test
    fun quickAccessCardsUseSculptedNordicFramesAndPreserveShortcutActions() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        val shortcuts = screen.substringAfter("private fun DashboardShortcutCard(")
            .substringBefore("\nprivate fun ")
        assertTrue("Shortcut cards need a stronger outer shadow and raised surface", shortcuts.contains(".shadow(8.dp") && shortcuts.contains("defaultElevation = 12.dp"))
        assertTrue("Shortcut cards need layered blue bevels and metallic edging", shortcuts.contains("Color(0xFF245B86)") && shortcuts.contains("Color(0xFFFFE7AA)") && shortcuts.contains("Color(0xFF071A2E)"))
        assertTrue("Shortcut medallions need a brighter inset metallic ring", shortcuts.contains("Brush.sweepGradient") && shortcuts.contains("Color(0xFFFFF0C2)"))
        assertTrue("The luminous top and lower rails must remain decorative", shortcuts.contains("fillMaxWidth(0.42f)") && shortcuts.contains("fillMaxWidth(0.28f)"))
        assertTrue("The complete accessible shortcut description and click action must remain", shortcuts.contains("dashboardShortcutAccessibilityLabel(title, description)") && shortcuts.contains(".clickable(onClick = onClick, role = Role.Button)"))
    }

    @Test
    fun quickAccessCardsHaveASecondInsetBevelAndKeepTheirTouchSurface() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        val shortcuts = screen.substringAfter("private fun DashboardShortcutCard(")
            .substringBefore("\\nprivate fun ")
        assertTrue("Shortcut plaques need a distinct inset metallic bevel", shortcuts.contains("Chanfrein intérieur") && shortcuts.contains("Modifier.fillMaxSize().padding(5.dp)") && shortcuts.contains("accentColor.copy(alpha = 0.62f)"))
        assertTrue("The inset bevel must remain decorative while the full card keeps its click action", shortcuts.contains(".clickable(onClick = onClick, role = Role.Button)") && shortcuts.contains("dashboardShortcutAccessibilityLabel(title, description)"))
    }

    @Test
    fun eventCardsUseModeTintedInsetBevelsAndKeepTheirActions() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        val events = screen.substringAfter("listOf(\n                        Triple(AdviceMode.GORILLA_LEGION")
            .substringBefore("BoxWithConstraints(Modifier.fillMaxWidth())")
        assertTrue("Event plaques need a mode-tinted inset metallic bevel", events.contains("Chanfrein intérieur coloré") && events.contains("eventAccent.copy(alpha = 0.68f)") && events.contains("Modifier.fillMaxSize().padding(4.dp)"))
        assertTrue("Gorilla, Cage and Turmoil actions must remain connected", events.contains("AdviceMode.GORILLA_LEGION") && events.contains("AdviceMode.TRIAL_CAGE") && events.contains("AdviceMode.TURMOIL_SURGE") && events.contains("onOpenEventMode(mode)"))
    }

    @Test
    fun overviewStatCardsUseAnInsetNordicBevelAndKeepAccessibleValues() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        val overview = screen.substringAfter("// Vue d'ensemble")
            .substringBefore("// Les raccourcis restent visibles")
        assertTrue("Overview stat tiles need a subtle inset metallic bevel", overview.contains("Fine arête intérieure or/glace") && overview.contains("Modifier.matchParentSize().padding(4.dp)") && overview.contains("dashboardIce.copy(alpha = 0.58f)"))
        assertTrue("Stat values and merged accessibility labels remain data-driven", overview.contains("dashboardStatAccessibilityLabel(stat.title, stat.value)") && overview.contains("stat.value") && overview.contains("heroesCount.toString()") && overview.contains("robotsCount.toString()") && overview.contains("resourcesCount.toString()"))
    }


    @Test
    fun finalOverviewStatUsesFullWidthOnTwoColumnPhoneLayout() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        val overview = screen.substringAfter("// Vue d'ensemble")
            .substringBefore("// Les raccourcis restent visibles")
        assertTrue("A lone final stat on a phone should expand across the row", overview.contains("if (line.size == 1) Modifier.fillMaxWidth() else Modifier.weight(1f)"))
        assertTrue("The spacer must not reserve half the row beside a full-width stat", overview.contains("if (line.size > 1) repeat(columns - line.size)"))
        assertTrue("The three data-backed stats remain in the overview", overview.contains("heroesCount.toString()") && overview.contains("robotsCount.toString()") && overview.contains("resourcesCount.toString()"))
    }



    @Test
    fun playerIdentityReducesWolfMedallionAndSpacingOnCompactPhones() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        val identity = screen.substringAfter("// Game identity is sourced")
            .substringBefore("// Le rôle et les priorités appartiennent au même suivi Coach.")
        assertTrue("Compact phones should reduce the app wolf medallion before squeezing player metadata", screen.contains("LocalConfiguration.current.screenWidthDp < 456") && identity.contains(".size(if (compactIdentity) 66.dp else 86.dp)"))
        assertTrue("Compact profile content should use tighter horizontal padding and spacing", identity.contains("if (compactIdentity) 10.dp else 14.dp") && identity.contains("if (compactIdentity) 8.dp else 12.dp"))
        assertTrue("Player name, server, alliance, rank and power remain in the identity card", identity.contains("displayedPlayerName") && identity.contains("SERVEUR $server") && identity.contains("allianceName") && identity.contains("allianceRank") && identity.contains("currentPower?.let"))
    }



    @Test
    fun quickAccessTilesSwitchCompositionWithoutDroppingDestinations() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }
            .take(6)
        val screen = roots.map {
            java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt")
        }.firstOrNull { it.isFile }?.readText()
            ?: error("Cannot locate DashboardScreen.kt")
        val card = screen.substringAfter("private fun DashboardShortcutCard(")
            .substringBefore("\nprivate fun ")
        assertTrue("Quick-access cards should switch to a horizontal composition when the cell has room", card.contains("val horizontalLayout = maxWidth >= 240.dp"))
        assertTrue("Wide cards should place the medallion beside the text", card.contains("if (horizontalLayout)") && card.contains("Row("))
        assertTrue("Narrow phone cards should retain the vertical composition", card.contains("} else {") && card.contains("Column("))
        assertTrue("Both compositions must retain the full title and description", card.contains("title,") && card.contains("description,"))
        assertTrue("All eight destinations must remain registered", screen.contains("onOpenHeroes") && screen.contains("onOpenRobots") && screen.contains("onOpenResources") && screen.contains("onOpenEvents") && screen.contains("onOpenCodes") && screen.contains("onOpenIdeas") && screen.contains("onOpenAlliance") && screen.contains("onOpenSettings"))
    }

    @Test
    fun coachRoleDescriptionLivesInsideTheActiveRolePanel() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }
            .take(6)
        val screen = roots.map {
            java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt")
        }.firstOrNull { it.isFile }?.readText()
            ?: error("Cannot locate DashboardScreen.kt")
        val coach = screen.substringAfter("// Le rôle et les priorités appartiennent au même suivi Coach.")
            .substringBefore("// Résumé du profil")
        val roleDescription = "dashboardRoleDescription(playerRole, currentLang)"
        assertTrue("The active role panel should contain the role explanation", coach.contains(roleDescription))
        assertTrue("The role explanation should be limited to two lines inside its summary panel", coach.contains("maxLines = 2") && coach.contains("overflow = TextOverflow.Ellipsis"))
        assertTrue("The role should not be repeated in a separate heading outside the active role panel", !coach.contains("Rôle du joueur"))
        assertTrue("Role selection chips must remain available", coach.contains("PlayerRole.entries.chunked(2)") && coach.contains("onSelectRole(role)"))
        assertTrue("Role chips should have an explicit localized selection label", coach.contains("CHOISIR UN RÔLE") && coach.contains("CHOOSE A ROLE") && coach.contains("SCEGLI UN RUOLO"))
        assertTrue("The role-selection label should remain visually subordinate to the active-role summary", coach.contains("MaterialTheme.typography.labelSmall") && coach.contains("letterSpacing = 0.8.sp"))
    }


    @Test
    fun coachObjectivesExposeTheirPriorityOrderWithoutChangingConfirmationState() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        val objectives = screen.substringAfter("coachSuggestions.take(3).forEachIndexed")
            .substringBefore("HorizontalDivider(color = dashboardGold.copy(alpha = 0.28f))")
        assertTrue("Coach should preserve its three highest-ranked suggestions in order", objectives.contains("coachSuggestions.take(3).forEachIndexed { priorityIndex, suggestion ->"))
        assertTrue("Each objective should show a visible numbered priority marker", objectives.contains("(priorityIndex + 1).toString()") && objectives.contains("modifier = Modifier.size(28.dp)"))
        assertTrue("The first priority should receive the gold emphasis", objectives.contains("if (priorityIndex == 0) dashboardGold"))
        assertTrue("Priority numbering must not replace the real confirmation state", objectives.contains("if (!suggestion.levelConfirmed)") && objectives.contains("dashboardText(currentLang, \"Confirmé\""))
    }


    @Test
    fun coachShowsLoadingBeforeTheNoObjectivesEmptyState() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        val coach = screen.substringAfter("val confirmedObjectives =")
            .substringBefore("coachSuggestions.take(3).forEachIndexed")
        assertTrue("The Coach should distinguish loading from an empty result", coach.contains("if (!coachProfileLoaded)") && coach.contains("else if (coachSuggestions.isEmpty())"))
        assertTrue("Loading should be visibly indicated without inventing objective data", coach.contains("CircularProgressIndicator") && coach.contains("Analyse des objectifs en cours…"))
        assertTrue("The empty state should only appear after the profile has loaded", coach.indexOf("if (!coachProfileLoaded)") < coach.indexOf("else if (coachSuggestions.isEmpty())"))
        assertTrue("The Coach should expose confirmation progress using only loaded suggestion data", screen.contains("val confirmationProgress = confirmedObjectives.toFloat() / coachSuggestions.size.toFloat()") && screen.contains("LinearProgressIndicator(") && screen.contains("Progression confirmée"))
    }

    @Test
    fun dashboardHeaderPlacesWolfMedallionBeforeBrandTitleAndKeepsSettingsAction() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        val header = screen.substringAfter("item {\n            Card(").substringBefore("item {\n            BoxWithConstraints")
        val wolf = header.indexOf(".size(58.dp)")
        val brand = header.indexOf("Text(\"LAND OF JAIL\"")
        assertTrue("The wolf medallion should lead the dashboard brand header", wolf >= 0 && brand > wolf)
        assertTrue("The settings action must remain visible in the header", header.contains("IconButton(onClick = onOpenSettings)"))
        assertTrue("The medallion and title need a deliberate breathing gap", header.contains("Spacer(Modifier.width(10.dp))"))
    }


    @Test
    fun playerServerAllianceAndRankShareOneIdentityFrame() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        val identity = screen.substringAfter("// Game identity is sourced")
            .substringBefore("// Le rôle et les priorités appartiennent au même suivi Coach.")
        val metadata = identity.substringAfter("// Server and alliance form one shared identity group;")
            .substringBefore("// La puissance appartient")
        assertTrue("Server, alliance and rank should share one outer metadata surface", metadata.contains("if (server.isNotBlank() || allianceName.isNotBlank() || allianceRank.isNotBlank())") && metadata.contains("color = Color(0xFF0A2946)") && metadata.contains("shape = RoundedCornerShape(11.dp)"))
        assertTrue("Server remains a separate row inside the shared identity frame", metadata.contains("SERVEUR $server") && metadata.contains("Icons.Outlined.Dns"))
        assertTrue("Alliance name and rank remain distinct and data-driven", metadata.contains("allianceName") && metadata.contains("allianceRank") && metadata.contains("Icons.Outlined.Shield"))
        assertTrue("The metadata group should retain a single outer frame and the rank badge", metadata.split("Surface(").size - 1 == 2)
        assertTrue("Power remains a separate highlighted metric after identity metadata", identity.contains("currentPower?.let"))
    }

    @Test
    fun stackedResourceAndEventPanelsUseTheSameAdaptiveGapAsWideLayouts() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        val panels = screen.substringAfter("val sideBySide = dashboardResourceEventSideBySide")
            .substringBefore("// Vue d'ensemble")
        assertTrue("The stacked phone/tablet layout should use its calculated adaptive panel gap", panels.contains("Column(verticalArrangement = Arrangement.spacedBy(panelGap))"))
        assertTrue("The side-by-side layout should keep the same calculated gap", panels.contains("horizontalArrangement = Arrangement.spacedBy(panelGap)"))
    }

    @Test
    fun overviewStatTilesUseCompactHorizontalIconAndValueComposition() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        val overview = screen.substringAfter("// Vue d'ensemble")
            .substringBefore("// Les raccourcis restent visibles")
        assertTrue("Overview stat tiles should place their icon beside the numeric value and label", overview.contains("horizontalArrangement = Arrangement.spacedBy(11.dp)") && overview.contains("Column(\n                                                Modifier.weight(1f)"))
        assertTrue("The stat tile should keep its raised blue surface and inset metallic edge", overview.contains("Brush.linearGradient(listOf(Color(0xFF245F8B), Color(0xFF123D64), Color(0xFF092744)))") && overview.contains("dashboardIce.copy(alpha = 0.58f)"))
        assertTrue("Stat values and accessible labels remain data-driven", overview.contains("stat.value") && overview.contains("dashboardStatAccessibilityLabel(stat.title, stat.value)"))
    }


    @Test
    fun coachPriorityCardsSeparateObjectiveTextFromConfirmationStatus() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        val priorities = screen.substringAfter("coachSuggestions.take(3).forEachIndexed")
            .substringBefore("dashboardText(currentLang, \"Ouvrir le Coach")
        assertTrue("Priority text and confirmation status should form a vertical content group", priorities.contains("Column(") && priorities.contains("verticalArrangement = Arrangement.spacedBy(5.dp)"))
        assertTrue("The confirmation badge should sit on its own aligned row", priorities.contains("horizontalArrangement = Arrangement.End"))
        assertTrue("Confirmed and review states must remain data-driven", priorities.contains("if (!suggestion.levelConfirmed)") && priorities.contains("Confirmé"))
        assertTrue("Priority numbering and the three-item limit must remain", screen.contains("coachSuggestions.take(3).forEachIndexed") && priorities.contains("(priorityIndex + 1).toString()"))
    }


    @Test
    fun resourceRowsKeepNamesAndQuantitiesReadableWithSeparateReviewStatus() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        val resourceGroup = screen.substringAfter("fun ResourceGroup(").substringBefore("fun EventPanel(")
        assertTrue("Resource rows should keep the name in a flexible two-line text area", resourceGroup.contains("record.nom") && resourceGroup.contains("maxLines = 2"))
        assertTrue("Quantity should have its own emphasized trailing surface", resourceGroup.contains("record.quantiteTexte") && resourceGroup.contains("fontWeight = FontWeight.Black"))
        assertTrue("Uncertain status should sit below the quantity, not compete with the name", resourceGroup.contains("Column(\n                                                horizontalAlignment = Alignment.End") && resourceGroup.contains("if (record.incertain)"))
        assertTrue("Bag, HUD and unknown origins must keep distinct accent colors", resourceGroup.contains("\"SAC\" -> Color(0xFF73DFFF)") && resourceGroup.contains("\"HUD\" -> Color(0xFFFFC857)") && resourceGroup.contains("else -> Color(0xFFB7A5FF)"))
    }

    @Test
    fun eventCardsCompactTheirMedallionsAndSpacingInNarrowPanels() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        val events = screen.substringAfter("val compactEventCards = maxWidth < 390.dp")
            .substringBefore("val sideBySide = dashboardResourceEventSideBySide")
        assertTrue("Event cards should detect narrow resource/event panels", events.contains("val compactEventCards = maxWidth < 390.dp"))
        assertTrue("Narrow event cards should reduce the medallion while preserving the larger tablet size", events.contains(".size(if (compactEventCards) 44.dp else 52.dp)"))
        assertTrue("Narrow event cards should reclaim horizontal space for their descriptions", events.contains("if (compactEventCards) 10.dp else 14.dp") && events.contains("if (compactEventCards) 9.dp else 12.dp"))
        assertTrue("Gorilla, Cage and Turmoil actions must remain available", events.contains("AdviceMode.GORILLA_LEGION") && events.contains("AdviceMode.TRIAL_CAGE") && events.contains("AdviceMode.TURMOIL_SURGE") && events.contains("onOpenEventMode(mode)"))
    }


    @Test
    fun eventPanelHeadingCanWrapWithoutOverflowingItsCompactCard() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        val heading = screen.substringAfter('testTag("dashboard-events-heading")')
            .substringBefore("BoxWithConstraints(Modifier.fillMaxWidth())")
        assertTrue("The event heading should use a compact title style", heading.contains("MaterialTheme.typography.titleSmall"))
        assertTrue("The heading may wrap to two lines on narrow panels", heading.contains("maxLines = 2") && heading.contains("TextOverflow.Ellipsis"))
        assertTrue("The event heading remains a semantic heading", heading.contains("semantics { heading() }"))
    }


    @Test
    fun resourceProvenanceHeadingsWrapAndRemainAccessible() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        val group = screen.substringAfter("fun ResourceGroup(").substringBefore("fun EventPanel(")
        assertTrue("Resource provenance headings should be visually stronger than row labels", group.contains("style = MaterialTheme.typography.titleSmall") && group.contains("fontWeight = FontWeight.ExtraBold"))
        assertTrue("Long bag and outside-bag headings should wrap instead of forcing the count off-screen", group.contains("maxLines = 2") && group.contains("TextOverflow.Ellipsis"))
        assertTrue("Each provenance group title should be exposed as a semantic heading", group.contains("Modifier.weight(1f).semantics { heading() }"))
        assertTrue("Bag, outside-bag and unknown provenance remain separate groups", screen.contains("Ressource dans le sac") && screen.contains("Ressource hors sac") && screen.contains("Origine à confirmer"))
    }


    @Test
    fun resourceQuantityColumnIsBoundedAndTruncatesLongValuesOnCompactScreens() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        val group = screen.substringAfter("fun ResourceGroup(").substringBefore("fun EventPanel(")
        assertTrue("Quantity and review status should share a bounded trailing column", group.contains("Modifier.widthIn(min = 72.dp, max = 116.dp)"))
        assertTrue("Long OCR quantities should not force resource names off-screen", group.contains("overflow = TextOverflow.Ellipsis"))
        assertTrue("Review state remains independently readable", group.contains("\"À vérifier\"") && group.contains("record.incertain"))
    }


    @Test
    fun eventShortcutCardsUseAccentRailBetweenTitleAndGuidance() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        val panel = screen.substringAfter("fun EventPanel(").substringBefore("BoxWithConstraints(Modifier.fillMaxWidth()) {\n                val sideBySide")
        assertTrue("Event titles should have a dedicated illuminated divider before Coach guidance", panel.contains("Modifier.width(34.dp).height(2.dp)") && panel.contains("Brush.horizontalGradient(listOf(eventAccent, dashboardGold.copy(alpha = 0.72f), Color.Transparent))"))
        assertTrue("Gorilla, Cage and Turmoil cards remain actionable", panel.contains("AdviceMode.GORILLA_LEGION") && panel.contains("AdviceMode.TRIAL_CAGE") && panel.contains("AdviceMode.TURMOIL_SURGE") && panel.contains("clickable(onClick = { onOpenEventMode(mode) }"))
    }


    @Test
    fun eventNamesAreSingleLineAccessibleHeadings() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        val panel = screen.substringAfter("fun EventPanel(").substringBefore("BoxWithConstraints(Modifier.fillMaxWidth()) {\n                val sideBySide")
        assertTrue("Each event title should be exposed as an accessible heading", panel.contains("modifier = Modifier.semantics { heading() }"))
        assertTrue("Event titles should stay on one line in compact cards", panel.contains("maxLines = 1") && panel.contains("overflow = TextOverflow.Ellipsis"))
        assertTrue("The three event labels remain localized", panel.contains("dashboardText(currentLang, \"Gorille\"") && panel.contains("dashboardText(currentLang, \"Cage\"") && panel.contains("dashboardText(currentLang, \"Tumulte\""))
    }


    @Test
    fun eventShortcutCardsAreStackedInAColumnWithConsistentSpacing() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        val panel = screen.substringAfter("fun EventPanel(").substringBefore("BoxWithConstraints(Modifier.fillMaxWidth()) {\n                val sideBySide")
        assertTrue("Event shortcuts inside BoxWithConstraints must be arranged in a Column, not overlap as Box children", panel.contains("Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {\n                    listOf("))
        assertTrue("All three event cards must remain in the same vertical list", panel.contains("AdviceMode.GORILLA_LEGION") && panel.contains("AdviceMode.TRIAL_CAGE") && panel.contains("AdviceMode.TURMOIL_SURGE"))
    }


    @Test
    fun playerIdentityRemainsVisibleWhenOnlyRankOrPowerIsAvailable() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        assertTrue(
            "Player identity card must not disappear when only alliance rank or power has been captured",
            screen.contains("if (displayedPlayerName.isNotBlank() || server.isNotBlank() || allianceName.isNotBlank() || allianceRank.isNotBlank() || currentPower != null)")
        )
    }


    @Test
    fun playerNameIsExposedAsAnAccessibleHeading() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        val identity = screen.substringAfter("if (displayedPlayerName.isNotBlank() || server.isNotBlank()")
            .substringBefore("// Vue d'ensemble")
        assertTrue(
            "The active player's displayed name should be an accessibility heading",
            identity.contains("displayedPlayerName,\n                                        modifier = Modifier.semantics { heading() }")
        )
    }


    @Test
    fun quickAccessTilesShareTheTallestHeightWithinEachRow() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        assertTrue("Each quick-access row must measure to its tallest tile", screen.contains("modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max)"))
        assertTrue("Every quick-access tile must fill the row's shared height", screen.contains("modifier = Modifier.weight(1f).fillMaxHeight()"))
    }


    @Test
    fun topBarUsesCompactLocalizedScanLabelOnNarrowPhones() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val chrome = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/AssistantNavigationChrome.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate AssistantNavigationChrome.kt")
        assertTrue("The top bar should switch to a short localized scan label below 400dp", chrome.contains("LocalConfiguration.current.screenWidthDp < 400"))
        assertTrue("The full scan label must remain available on wider screens", chrome.contains("AppLanguage.FR -> \"Analyser l’écran\""))
        assertTrue("The compact French scan label must remain localized", chrome.contains("AppLanguage.FR -> \"Analyser\""))
    }


    @Test
    fun activeProfileSelectorShowsIdentityLabelAndAccountIcon() {
        val chrome = java.io.File("src/main/java/com/landsofjail/assistant/ui/AssistantNavigationChrome.kt").readText()
        assertTrue(chrome.contains("Icons.Outlined.AccountCircle"))
        assertTrue(chrome.contains("COMPTE ACTIF"))
        assertTrue(chrome.contains("ACTIVE ACCOUNT"))
        assertTrue(chrome.contains("activeProfileName"))
    }


    @Test
    fun powerPlaqueCompactsItsIconPaddingAndValueOnPhones() {
        val dashboard = java.io.File("src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt").readText()
        assertTrue(dashboard.contains("if (compactIdentity) 9.dp else 12.dp"))
        assertTrue(dashboard.contains("if (compactIdentity) 36.dp else 42.dp"))
        assertTrue(dashboard.contains("fontSize = if (compactIdentity) 23.sp else 28.sp"))
    }


    @Test
    fun dashboardExposesEveryExistingCalculatorAndPreparationSubTabWithoutRemovingQuickAccess() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        val app = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/LandsOfJailApp.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate LandsOfJailApp.kt")
        val destinations = listOf("BATIMENTS", "FORTICLAD", "FORTICLAD_LAB", "HEROS_OBJETS", "ROUTINE", "PREPA_SVS", "OBJECTIFS", "EVENEMENTS", "COACH")
        assertTrue("The dashboard must expose the separate calculator/preparation group", screen.contains("Calculateurs & préparation") && screen.contains("Calculators & preparation"))
        assertTrue("Every existing Resources sub-tab except the already visible inventory must get a direct shortcut", destinations.all { screen.contains("ResourceSubTab.$it") })
        assertTrue("Shortcuts must navigate to the existing Resources screen and select the chosen sub-tab", screen.contains("onOpenResourceSubTab(tab)") && app.contains("onOpenResourceSubTab = { subTab -> resourceInitialSubTab = subTab; currentTab = AssistantTab.RESSOURCES }"))
        assertTrue("The original eight dashboard destinations remain available", listOf("onOpenHeroes", "onOpenRobots", "onOpenResources", "onOpenEvents", "onOpenCodes", "onOpenIdeas", "onOpenAlliance", "onOpenSettings").all { screen.contains(it) })
    }

    @Test
    fun calculatorAndPreparationGroupAppearsBeforeGeneralQuickAccess() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        val calculatorIndex = screen.indexOf("Accès direct aux calculateurs et préparations")
        val quickAccessIndex = screen.indexOf("Les raccourcis restent visibles sur l'accueil")
        assertTrue("The calculator and preparation group should be encountered before general shortcuts", calculatorIndex >= 0 && quickAccessIndex > calculatorIndex)
        assertTrue("All existing calculator destinations must remain available", listOf("BATIMENTS", "FORTICLAD", "FORTICLAD_LAB", "HEROS_OBJETS", "ROUTINE", "PREPA_SVS", "OBJECTIFS", "EVENEMENTS", "COACH").all { screen.contains("ResourceSubTab.$it") })
        assertTrue("General navigation shortcuts must remain present", listOf("onOpenHeroes", "onOpenRobots", "onOpenResources", "onOpenEvents", "onOpenCodes", "onOpenIdeas", "onOpenAlliance", "onOpenSettings").all { screen.contains(it) })
    }

    @Test
    fun calculatorShortcutsAreSplitIntoProgressionAndPlanningGroupsWithoutDroppingDestinations() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        assertTrue("Building and Forticlad tools need a clear group heading", screen.contains("BÂTIMENTS & FORTICLAD") && screen.contains("BUILDINGS & FORTICLAD"))
        assertTrue("Hero tools and preparation need a separate group heading", screen.contains("HÉROS & PRÉPARATION") && screen.contains("HEROES & PREPARATION"))
        assertTrue("Tracking and Coach need their own group heading", screen.contains("SUIVI & COACH") && screen.contains("TRACKING & COACH"))
        assertTrue("The nine shortcuts remain partitioned into three ordered groups", screen.contains("calculatorShortcuts.take(3)") && screen.contains("calculatorShortcuts.drop(3).take(3)") && screen.contains("calculatorShortcuts.drop(6)"))
        assertTrue("Every calculator and preparation destination is retained", listOf("BATIMENTS", "FORTICLAD", "FORTICLAD_LAB", "HEROS_OBJETS", "ROUTINE", "PREPA_SVS", "OBJECTIFS", "EVENEMENTS", "COACH").all { screen.contains("ResourceSubTab.$it") })
    }

    @Test
    fun optionalGamerMallStoreIsVisibleOnDashboardAndOpensTheExistingExternalRechargeFlow() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        val app = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/LandsOfJailApp.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate LandsOfJailApp.kt")
        val settings = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/SettingsScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate SettingsScreen.kt")
        assertTrue("The optional store must have its own visible dashboard section", screen.contains("Packs & recharge facultatifs") && screen.contains("Optional packs & top-up"))
        assertTrue("The dashboard store shortcut must use its dedicated callback", screen.contains("onClick = onOpenRechargeStore") && app.contains("onOpenRechargeStore = {"))
        assertTrue("The shortcut must open the exact existing GamerMall recharge URL", app.contains("https://www.gamermall.net/global/loj/recharge"))
        assertTrue("The settings entry remains available as a second route", settings.contains("Boutique de recharge") && settings.contains("https://www.gamermall.net/global/loj/recharge"))
        assertTrue("The purchase is explicitly external and optional", screen.contains("Paiement et livraison restent gérés par GamerMall") && screen.contains("Aucune fonction de base"))
    }

    @Test
    fun quickAccessDestinationsAreGroupedWithoutRemovingAnyNavigationTarget() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        assertTrue("Gameplay destinations should have their own localized group heading", screen.contains("ÉQUIPEMENT & JEU") && screen.contains("GAMEPLAY"))
        assertTrue("Alliance and utility destinations should have their own localized group heading", screen.contains("ALLIANCE & OUTILS") && screen.contains("ALLIANCE & TOOLS"))
        assertTrue("All eight destinations must remain registered", listOf("onOpenHeroes", "onOpenRobots", "onOpenResources", "onOpenEvents", "onOpenCodes", "onOpenIdeas", "onOpenAlliance", "onOpenSettings").all { screen.contains(it) })
        assertTrue("Each group must retain the adaptive phone/tablet column count", screen.contains("group.chunked(columns)"))
    }


    @Test
    fun resourceRowsStackNamesAndQuantitiesInVeryNarrowPanels() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val screen = roots.map { java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt") }
            .firstOrNull { it.isFile }?.readText() ?: error("Cannot locate DashboardScreen.kt")
        val group = screen.substringAfter("fun ResourceGroup(").substringBefore("ResourceGroup(\n                            dashboardText(currentLang, \"Ressource dans le sac\"")
        assertTrue("Resource rows should detect narrow resource panels", group.contains("val stackedResourceRow = maxWidth < 340.dp"))
        assertTrue("Narrow resource rows should stack the name and quantity", group.contains("if (stackedResourceRow)") && group.contains("resourceQuantity()"))
        assertTrue("Wider resource rows should retain the side-by-side layout", group.contains("else {\n                                                Row("))
        assertTrue("Uncertainty remains tied to the existing record flag", group.contains("if (record.incertain)"))

        assertTrue("The local ResourceGroup composable must have a complete closing block", group.trimEnd().endsWith("}"))
    }

}
