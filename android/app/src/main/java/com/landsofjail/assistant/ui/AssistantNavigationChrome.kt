package com.landsofjail.assistant.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalConfiguration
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
        colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
            containerColor = Color(0xFF0A2744),
            titleContentColor = Color(0xFFF4F7FC),
            actionIconContentColor = Color(0xFF8FDFFF)
        ),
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
            Box {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF12395C),
                    tonalElevation = 4.dp,
                    border = BorderStroke(
                        1.dp,
                        Brush.horizontalGradient(listOf(Color(0xFFFFD978), Color(0xFF67D8FF), Color(0xFFFFD978)))
                    )
                ) {
                    TextButton(
                        onClick = { showLanguageMenu = true },
                        colors = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = Color(0xFFBDEEFF)),
                        modifier = Modifier.heightIn(min = 40.dp).testTag("assistant-language-selector"),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Row(
                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Language,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(currentLang.label, fontWeight = FontWeight.ExtraBold)
                        }
                    }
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
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFF173B5C),
                tonalElevation = 4.dp,
                border = BorderStroke(1.dp, Brush.horizontalGradient(listOf(Color(0xFFFFD978), Color(0xFF67D8FF))))
            ) {
                TextButton(
                    onClick = onAnalyzeScreen,
                    colors = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = Color(0xFFFFE6A3)),
                    modifier = Modifier.heightIn(min = 40.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    val compactTopBar = LocalConfiguration.current.screenWidthDp < 400
                    Text(
                        if (compactTopBar) {
                            when (currentLang) {
                                AppLanguage.FR -> "Analyser"
                                AppLanguage.TR -> "Tara"
                                AppLanguage.RU -> "Скан"
                                AppLanguage.ZH -> "扫描"
                                AppLanguage.DE -> "Scannen"
                                AppLanguage.IT -> "Scansiona"
                                AppLanguage.EN -> "Scan"
                            }
                        } else {
                            when (currentLang) {
                                AppLanguage.FR -> "Analyser l’écran"
                                AppLanguage.TR -> "Ekranı Tara"
                                AppLanguage.RU -> "Сканировать"
                                AppLanguage.ZH -> "扫描屏幕"
                                AppLanguage.DE -> "Scannen"
                                AppLanguage.IT -> "Analizza schermata"
                                AppLanguage.EN -> "Scan screen"
                            }
                        },
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    )
}

/**
 * Compact single dropdown for all destinations. The selected destination is
 * always visible; every existing tab remains available from the menu.
 */
@Composable
internal fun AssistantDestinationBar(
    currentTab: AssistantTab,
    currentLang: AppLanguage,
    onSelectDestination: (AssistantTab) -> Unit
) {
    var showDestinations by remember { mutableStateOf(false) }
    Surface(
        modifier = Modifier.shadow(10.dp, RoundedCornerShape(14.dp)),
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF071D34),
        contentColor = Color(0xFFEAF5FF),
        tonalElevation = 10.dp,
        border = BorderStroke(1.5.dp, Brush.horizontalGradient(listOf(Color(0xFFFFE6A0), Color(0xFF67D8FF), Color(0xFFFFD978))))
    ) {
        Box(
            modifier = Modifier.fillMaxWidth()
                .background(
                    Brush.linearGradient(listOf(Color(0xFF245A82), Color(0xFF123B60), Color(0xFF071A2E))),
                    RoundedCornerShape(13.dp)
                )
                .border(
                    1.dp,
                    Brush.verticalGradient(listOf(Color(0x99FFFFFF), Color(0x6658BDEB), Color(0x663B6384))),
                    RoundedCornerShape(13.dp)
                )
                .padding(horizontal = 12.dp, vertical = 4.dp)
                .testTag("assistant-destination-list")
        ) {
            // Le chanfrein intérieur donne au sélecteur la même profondeur
            // métallique que les plaques du tableau de bord, sans changer le menu.
            Box(
                Modifier.matchParentSize().padding(3.dp)
                    .border(
                        0.75.dp,
                        Brush.verticalGradient(listOf(Color(0x66FFFFFF), Color(0x554CA7D0), Color.Transparent)),
                        RoundedCornerShape(10.dp)
                    )
            )
            TextButton(
                onClick = { showDestinations = true },
                colors = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = Color(0xFF9ADFFF)),
                modifier = Modifier.fillMaxWidth().testTag("assistant-destination-menu-trigger")
            ) {
                Text(
                    currentTab.titleFor(currentLang),
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Icon(
                    imageVector = Icons.Outlined.KeyboardArrowDown,
                    contentDescription = when (currentLang) {
                        AppLanguage.FR -> "Afficher les rubriques"
                        AppLanguage.EN -> "Show sections"
                        AppLanguage.DE -> "Bereiche anzeigen"
                        AppLanguage.TR -> "Bölümleri göster"
                        AppLanguage.RU -> "Показать разделы"
                        AppLanguage.ZH -> "显示栏目"
                        AppLanguage.IT -> "Mostra sezioni"
                    }
                )
            }
            DropdownMenu(
                expanded = showDestinations,
                onDismissRequest = { showDestinations = false }
            ) {
                AssistantTab.entries.forEach { destination ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                destination.titleFor(currentLang),
                                fontWeight = if (currentTab == destination) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        onClick = {
                            showDestinations = false
                            onSelectDestination(destination)
                        }
                    )
                }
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
    currentLang: AppLanguage,
    profiles: List<Pair<String, String>>,
    onSelectProfile: (String) -> Unit,
    onAddProfile: () -> Unit
) {
    var showProfilesMenu by remember { mutableStateOf(false) }
    Surface(
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 4.dp)
            .testTag("assistant-profile-selector"),
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF0D2B49),
        contentColor = Color(0xFFEAF5FF),
        tonalElevation = 6.dp,
        border = BorderStroke(1.dp, Brush.horizontalGradient(listOf(Color(0xFF67D8FF), Color(0xFFFFD978), Color(0xFF67D8FF))))
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val compact = maxWidth < 390.dp
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 0.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AccountCircle,
                        contentDescription = null,
                        tint = Color(0xFF8FDFFF),
                        modifier = Modifier.size(22.dp)
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        Text(
                            when (currentLang) {
                                AppLanguage.FR -> "COMPTE ACTIF"
                                AppLanguage.EN -> "ACTIVE ACCOUNT"
                                AppLanguage.DE -> "AKTIVES KONTO"
                                AppLanguage.TR -> "ETKİN HESAP"
                                AppLanguage.RU -> "АКТИВНЫЙ АККАУНТ"
                                AppLanguage.ZH -> "当前账号"
                                AppLanguage.IT -> "ACCOUNT ATTIVO"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFFFD978),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            activeProfileName,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFEAF5FF),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (!compact) {
                        profileChangeAction(showProfilesMenu, { showProfilesMenu = true }, { showProfilesMenu = false }, currentLang, profiles, {
                            showProfilesMenu = false
                            onSelectProfile(it)
                        })
                        profileAddAction(currentLang, onAddProfile)
                    }
                }
                if (compact) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        profileChangeAction(showProfilesMenu, { showProfilesMenu = true }, currentLang, profiles, {
                            showProfilesMenu = false
                            onSelectProfile(it)
                        })
                        profileAddAction(currentLang, onAddProfile)
                    }
                }
            }
        }
    }
}

 
@Composable
private fun profileChangeAction(
    showProfilesMenu: Boolean,
    onOpenMenu: () -> Unit,
    onDismissMenu: () -> Unit,
    currentLang: AppLanguage,
    profiles: List<Pair<String, String>>,
    onSelectProfile: (String) -> Unit
) {
    Box {
        TextButton(
            onClick = onOpenMenu,
            colors = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = Color(0xFF9ADFFF)),
            modifier = Modifier.testTag("assistant-profile-change")
        ) {
            Text(when (currentLang) {
                AppLanguage.FR -> "Changer"
                AppLanguage.EN -> "Switch"
                AppLanguage.DE -> "Wechseln"
                AppLanguage.TR -> "Değiştir"
                AppLanguage.RU -> "Сменить"
                AppLanguage.ZH -> "切换"
                AppLanguage.IT -> "Cambia"
            })
        }
        DropdownMenu(expanded = showProfilesMenu, onDismissRequest = onDismissMenu) {
            profiles.forEach { (profileId, profileName) ->
                DropdownMenuItem(
                    text = { Text(profileName) },
                    onClick = { onSelectProfile(profileId) }
                )
            }
        }
    }
}

@Composable
private fun profileAddAction(currentLang: AppLanguage, onAddProfile: () -> Unit) {
    TextButton(
        onClick = onAddProfile,
        colors = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = Color(0xFFFFD978)),
        modifier = Modifier.testTag("assistant-profile-add")
    ) {
        Text(when (currentLang) {
            AppLanguage.FR -> "+ Profil"
            AppLanguage.EN -> "+ Profile"
            AppLanguage.DE -> "+ Profil"
            AppLanguage.TR -> "+ Profil"
            AppLanguage.RU -> "+ Профиль"
            AppLanguage.ZH -> "+ 添加账号"
            AppLanguage.IT -> "+ Profilo"
        })
    }
}
