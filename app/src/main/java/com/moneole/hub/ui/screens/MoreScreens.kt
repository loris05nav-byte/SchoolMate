package com.moneole.hub.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.Mail
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Timeline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moneole.hub.BuildConfig
import com.moneole.hub.domain.SchoolSource
import com.moneole.hub.ui.components.AppCard
import com.moneole.hub.ui.components.Avatar
import com.moneole.hub.ui.components.ClickableRow
import com.moneole.hub.ui.components.LabelValue
import com.moneole.hub.ui.components.SectionHeader
import com.moneole.hub.ui.navigation.Routes
import com.moneole.hub.ui.theme.LocalStatusColors
import com.moneole.hub.viewmodel.SettingsViewModel

@Composable
private fun ScreenColumn(content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit) {
    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            Modifier.fillMaxHeight().widthIn(max = 720.dp).fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

@Composable
fun MoreScreen(onNavigate: (String) -> Unit) {
    val entries = listOf(
        Triple(Icons.Outlined.EventBusy, "Absences et retards", Routes.ABSENCES),
        Triple(Icons.Outlined.Gavel, "Vie scolaire", Routes.VIE_SCOLAIRE),
        Triple(Icons.Outlined.Mail, "Messages", Routes.MESSAGES),
        Triple(Icons.Outlined.Timeline, "Activité récente", Routes.TIMELINE),
        Triple(Icons.Outlined.Person, "Profil", Routes.PROFILE),
        Triple(Icons.Outlined.Settings, "Paramètres", Routes.SETTINGS),
    )
    ScreenColumn {
        item {
            AppCard(contentPadding = PaddingValues(vertical = 4.dp, horizontal = 4.dp)) {
                Column {
                    entries.forEachIndexed { i, (icon, label, route) ->
                        if (i > 0) HorizontalDivider(Modifier.padding(start = 56.dp), color = MaterialTheme.colorScheme.outlineVariant)
                        MenuRow(icon, label) { onNavigate(route) }
                    }
                }
            }
        }
    }
}

@Composable
private fun MenuRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    ClickableRow(onClick) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(16.dp))
            Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun ProfileScreen(vm: SettingsViewModel, onLoggedOut: () -> Unit) {
    val profile by vm.profile.collectAsStateWithLifecycle()
    val loggedOut by vm.loggedOut.collectAsStateWithLifecycle()
    LaunchedEffect(loggedOut) { if (loggedOut) onLoggedOut() }
    var confirm by remember { mutableStateOf(false) }

    ScreenColumn {
        item {
            AppCard {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Avatar(profile?.firstName, profile?.photoUrl, 72.dp)
                    Text(profile?.fullName.orEmpty().ifBlank { "Élève" }, style = MaterialTheme.typography.titleLarge)
                    Text(
                        listOfNotNull(profile?.className?.takeIf { it.isNotBlank() }, profile?.school?.takeIf { it.isNotBlank() })
                            .joinToString(" · "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        item {
            AppCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    LabelValue("Source des données", if (profile?.source == SchoolSource.PRONOTE) "Pronote" else "EcoleDirecte")
                    LabelValue("Classe", profile?.className.orEmpty().ifBlank { "–" })
                    LabelValue("Établissement", profile?.school.orEmpty().ifBlank { "–" })
                    if (profile?.source == SchoolSource.ECOLEDIRECTE) LabelValue("Identifiant élève EcoleDirecte", profile?.studentId.toString())
                }
            }
        }
        item { LogoutButton { confirm = true } }
    }
    if (confirm) LogoutDialog(onConfirm = { confirm = false; vm.logout() }, onDismiss = { confirm = false })
}

@Composable
fun SettingsScreen(vm: SettingsViewModel, onLoggedOut: () -> Unit) {
    val dark by vm.darkMode.collectAsStateWithLifecycle()
    val pronote by vm.pronoteEnabled.collectAsStateWithLifecycle()
    val loggedOut by vm.loggedOut.collectAsStateWithLifecycle()
    LaunchedEffect(loggedOut) { if (loggedOut) onLoggedOut() }
    var confirm by remember { mutableStateOf(false) }

    ScreenColumn {
        item { SectionHeader("Affichage") }
        item {
            AppCard {
                SwitchRow(Icons.Outlined.DarkMode, "Mode sombre", "Thème clair par défaut", dark, vm::setDarkMode)
            }
        }
        item { SectionHeader("Sources") }
        item {
            AppCard {
                SwitchRow(Icons.Outlined.School, "Activer Pronote",
                    "Affiche le choix Pronote à la connexion. Désactivé : tout le module Pronote est masqué.",
                    pronote, vm::setPronoteEnabled)
            }
        }
        item { SectionHeader("Confidentialité") }
        item {
            AppCard {
                Text(
                    "Le token de session et les identifiants mémorisés sont chiffrés sur l'appareil (Android Keystore). " +
                        "Aucune donnée n'est envoyée ailleurs qu'à EcoleDirecte ou Pronote. Aucune publicité, aucun suivi.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item { LogoutButton { confirm = true } }
        item {
            Text("Mon Ecole Hub ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.fillMaxWidth())
        }
    }
    if (confirm) LogoutDialog(onConfirm = { confirm = false; vm.logout() }, onDismiss = { confirm = false })
}

@Composable
private fun SwitchRow(icon: ImageVector, title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun LogoutButton(onClick: () -> Unit) {
    val error = LocalStatusColors.current.error
    OutlinedButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Icon(Icons.AutoMirrored.Outlined.Logout, null, tint = error)
        Spacer(Modifier.width(8.dp))
        Text("Déconnexion", color = error)
    }
}

@Composable
private fun LogoutDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Se déconnecter ?") },
        text = { Text("Le token, les identifiants mémorisés et toutes les données en cache seront supprimés de l'appareil.") },
        confirmButton = { TextButton(onClick = onConfirm) { Text("Déconnexion") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
    )
}
