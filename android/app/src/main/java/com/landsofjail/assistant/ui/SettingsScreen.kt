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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import com.landsofjail.assistant.data.SupabaseAuthRepository
import kotlinx.coroutines.launch
import com.landsofjail.assistant.model.AppLanguage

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
    auth: SupabaseAuthRepository
) {
    val scope = rememberCoroutineScope()
    var session by remember { mutableStateOf(auth.currentSession()) }
    var busy by remember { mutableStateOf(false) }
    var confirmLogout by remember { mutableStateOf(false) }
    var accountMessage by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { session = auth.currentSession() }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        androidx.compose.material3.Icon(Icons.Outlined.Language, contentDescription = null)
                        Text("Langue", style = MaterialTheme.typography.titleMedium)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AppLanguage.entries.forEach { lang ->
                            androidx.compose.material3.OutlinedButton(
                                onClick = { onChangeLang(lang) },
                                enabled = lang != currentLang
                            ) { Text(lang.code.uppercase()) }
                        }
                    }
                }
            }
        }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        androidx.compose.material3.Icon(Icons.Outlined.Logout, contentDescription = null)
                        Text("Compte connecté", style = MaterialTheme.typography.titleMedium)
                    }
                    if (session != null) {
                        Text("Connecté : ${session?.email.orEmpty()}")
                        Text("La déconnexion ne supprime pas les profils ni les données de jeu enregistrés sur cet appareil.", style = MaterialTheme.typography.bodySmall)
                        OutlinedButton(onClick = { confirmLogout = true }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                            if (busy) CircularProgressIndicator(Modifier.width(18.dp), strokeWidth = 2.dp)
                            else androidx.compose.material3.Icon(Icons.Outlined.Logout, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Se déconnecter")
                        }
                    } else {
                        Text("Aucun compte connecté. La connexion et la création de compte seront disponibles dans l’espace Alliance.", style = MaterialTheme.typography.bodySmall)
                    }
                    accountMessage?.let { Text(it, color = MaterialTheme.colorScheme.secondary) }
                }
            }
        }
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
    if (confirmLogout) {
        AlertDialog(
            onDismissRequest = { if (!busy) confirmLogout = false },
            title = { Text("Confirmer la déconnexion") },
            text = { Text("Veux-tu te déconnecter de ce compte ? Tes profils de jeu locaux seront conservés.") },
            confirmButton = {
                Button(enabled = !busy, onClick = {
                    confirmLogout = false
                    scope.launch {
                        busy = true
                        auth.signOut().onSuccess {
                            session = null
                            accountMessage = "Déconnexion effectuée."
                        }.onFailure {
                            accountMessage = "Déconnexion impossible : \${it.message ?: "erreur inconnue"}"
                        }
                        busy = false
                    }
                }) { Text("Confirmer") }
            },
            dismissButton = { TextButton(onClick = { confirmLogout = false }, enabled = !busy) { Text("Annuler") } }
        )
    }
}
