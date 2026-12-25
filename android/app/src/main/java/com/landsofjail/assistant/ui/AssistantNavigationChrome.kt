package com.landsofjail.assistant.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.landsofjail.assistant.model.AppLanguage

/**
 * Shared application header. The caller retains ownership of language state
 * and scan navigation so the authenticated app and Compose tests exercise the
 * same UI without creating or bypassing an authentication session.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AssistantTopBar(
    currentLang: AppLanguage,
    onLanguageChange: (AppLanguage) -> Unit,
    onAnalyzeScreen: () -> Unit,
    onHome: () -> Unit
) {
    var showLanguageMenu by remember { mutableStateOf(false) }
    TopAppBar(
        title = {
            Text(
                "Lands of Jail",
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        actions = {
            IconButton(onClick = onHome) {
                Icon(
                    imageVector = Icons.Outlined.Home,
                    contentDescription = when (currentLang) {
                        AppLanguage.FR -> "Accueil"
                        AppLanguage.EN -> "Home"
                        AppLanguage.DE -> "Startseite"
                        AppLanguage.TR -> "Ana sayfa"
                        AppLanguage.RU -> "Главная"
                        AppLanguage.ZH -> "主页"
                        AppLanguage.IT -> "Home"
                    }
                )
            }
            androidx.compose.foundation.layout.Box {
                TextButton(onClick = { showLanguageMenu = true }) {
                    Text(currentLang.label)
                }
                DropdownMenu(
                    expanded = showLanguageMenu,
                    onDismissRequest = { showLanguageMenu = false }
                ) {
                    AppLanguage.entries.forEach { language ->
                        DropdownMenuItem(
                            text = { Text(language.label) },
                            onClick = {
                                onLanguageChange(language)
                                showLanguageMenu = false
                            }
                        )
                    }
                }
            }
            TextButton(onClick = onAnalyzeScreen) {
                Text(
                    when (currentLang) {
                        AppLanguage.FR -> "Analyser l’écran"
                        AppLanguage.TR -> "Ekranı Tara"
                        AppLanguage.RU -> "Сканировать"
                        AppLanguage.ZH -> "扫描屏幕"
                        AppLanguage.DE -> "Scannen"
                        AppLanguage.IT -> "Analizza schermata"
                        AppLanguage.EN -> "Scan screen"
                    },
                    maxLines = 1
                )
            }
        }
    )
}

/**
 * The persistent nine-destination navigation shared by the real Scaffold and
 * the isolated Compose chrome test. Selection remains owned by the caller.
 */
@Composable
internal fun AssistantDestinationBar(
    currentTab: AssistantTab,
    currentLang: AppLanguage,
    onSelectDestination: (AssistantTab) -> Unit
) {
    val tabListState = rememberLazyListState()
    LaunchedEffect(currentTab) {
        val selectedIndex = AssistantTab.entries.indexOf(currentTab)
        if (selectedIndex >= 0) tabListState.animateScrollToItem(selectedIndex)
    }
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 6.dp
    ) {
        LazyRow(
            state = tabListState,
            modifier = Modifier.fillMaxWidth().testTag("assistant-destination-list"),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items(AssistantTab.entries.toList()) { destination ->
                FilterChip(
                    selected = currentTab == destination,
                    onClick = { onSelectDestination(destination) },
                    label = { Text(destination.titleFor(currentLang), maxLines = 1) }
                )
            }
        }
    }
}


/**
 * Existing active-game-profile row extracted without changing its placement
 * or owning profile creation/switching state.
 */
@Composable
internal fun AssistantProfileSelectorRow(
    activeProfileName: String,
    profiles: List<Pair<String, String>>,
    onSelectProfile: (String) -> Unit,
    onAddProfile: () -> Unit
) {
    var showProfilesMenu by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 4.dp)
            .testTag("assistant-profile-selector"),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            "Compte : $activeProfileName",
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        androidx.compose.foundation.layout.Box {
            TextButton(
                onClick = { showProfilesMenu = true },
                modifier = Modifier.testTag("assistant-profile-change")
            ) { Text("Changer") }
            DropdownMenu(
                expanded = showProfilesMenu,
                onDismissRequest = { showProfilesMenu = false }
            ) {
                profiles.forEach { (profileId, profileName) ->
                    DropdownMenuItem(
                        text = { Text(profileName) },
                        onClick = {
                            showProfilesMenu = false
                            onSelectProfile(profileId)
                        }
                    )
                }
            }
        }
        TextButton(
            onClick = onAddProfile,
            modifier = Modifier.testTag("assistant-profile-add")
        ) { Text("+ Profil") }
    }
}
