package com.landsofjail.assistant.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.weight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import com.landsofjail.assistant.model.AppLanguage
import com.landsofjail.assistant.model.SavedPlayerProfile

@Composable
internal fun SettingsScreenExtracted(
    currentLang: AppLanguage,
    onChangeLang: (AppLanguage) -> Unit,
    hasUsagePermission: Boolean,
    hasOverlayPermission: Boolean,
    alwaysKeepOverlay: Boolean,
    onToggleAlwaysKeepOverlay: (Boolean) -> Unit,
    packageFilter: String,
    onPackageFilterChange: (String) -> Unit,
    onOpenUsageSettings: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    cloudProfiles: List<SavedPlayerProfile>,
    onRestoreCloudProfile: (SavedPlayerProfile) -> Unit
) {
    var languageMenuExpanded by remember { mutableStateOf(false) }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        androidx.compose.material3.Icon(Icons.Outlined.Language, contentDescription = null)
                        Text("Langue", style = MaterialTheme.typography.titleMedium)
                    }
                    androidx.compose.foundation.layout.Box {
                        androidx.compose.material3.OutlinedButton(
                            onClick = { languageMenuExpanded = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("${currentLang.label}  ▾")
                        }
                        androidx.compose.material3.DropdownMenu(
                            expanded = languageMenuExpanded,
                            onDismissRequest = { languageMenuExpanded = false }
                        ) {
                            AppLanguage.entries.forEach { lang ->
                                androidx.compose.material3.DropdownMenuItem(
                                    text = { Text(lang.label) },
                                    onClick = {
                                        languageMenuExpanded = false
                                        if (lang != currentLang) onChangeLang(lang)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
        item { SupabaseAccountCard(language = currentLang) }
        item { CloudPlayerProfileBackupCard(language = currentLang, localProfiles = cloudProfiles, onRestoreProfile = onRestoreCloudProfile) }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        androidx.compose.material3.Icon(Icons.Outlined.Security, contentDescription = null)
                        Text("Autorisations Android", style = MaterialTheme.typography.titleMedium)
                    }
                    Text("Accès aux données d’utilisation : ${if (hasUsagePermission) "Activé" else "À autoriser"}")
                    Button(onClick = onOpenUsageSettings, modifier = Modifier.fillMaxWidth()) { Text("Ouvrir les paramètres d’utilisation") }
                    Text("Affichage par-dessus les autres applications : ${if (hasOverlayPermission) "Activé" else "À autoriser"}")
                    Button(onClick = onOpenOverlaySettings, modifier = Modifier.fillMaxWidth()) { Text("Autoriser l’affichage superposé") }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Garder la fenêtre flottante active", modifier = Modifier.weight(1f))
                        Switch(checked = alwaysKeepOverlay, onCheckedChange = onToggleAlwaysKeepOverlay)
                    }
                }
            }
        }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        androidx.compose.material3.Icon(Icons.Outlined.Tune, contentDescription = null)
                        Text("Détection du jeu", style = MaterialTheme.typography.titleMedium)
                    }
                    OutlinedTextField(
                        value = packageFilter,
                        onValueChange = onPackageFilterChange,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Nom du paquet Android du jeu") },
                        singleLine = true
                    )
                }
            }
        }
    }
}
