package com.moneole.hub.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.moneole.hub.ui.components.GradientSurface
import com.moneole.hub.ui.components.IconTile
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
            contentPadding = PaddingValues(com.moneole.hub.ui.adaptive.LocalWindowInfo.current.horizontalPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

@Composable
fun MoreScreen(onNavigate: (String) -> Unit) {
    val main = listOf(
        MenuEntry(Icons.Outlined.EventBusy, "Absences et retards", "Compteurs, motifs, justificatifs", Routes.ABSENCES, Color(0xFFEF4444)),
        MenuEntry(Icons.Outlined.Gavel, "Vie scolaire", "Sanctions, punitions, encouragements", Routes.VIE_SCOLAIRE, Color(0xFFF59E0B)),
        MenuEntry(Icons.Outlined.Mail, "Messages", "Messagerie EcoleDirecte", Routes.MESSAGES, Color(0xFF3B82F6)),
        MenuEntry(Icons.Outlined.Timeline, "Activité récente", "Fil des dernières nouveautés", Routes.TIMELINE, Color(0xFF8B5CF6)),
    )
    val account = listOf(
        MenuEntry(Icons.Outlined.Person, "Profil", "Élève, classe, établissement", Routes.PROFILE, Color(0xFF10B981)),
        MenuEntry(Icons.Outlined.Settings, "Paramètres", "Thème, Pronote, déconnexion", Routes.SETTINGS, Color(0xFF64748B)),
    )
    ScreenColumn {
        item { SectionHeader("Vie de l'élève") }
        item { MenuCard(main, onNavigate) }
        item { SectionHeader("Compte") }
        item { MenuCard(account, onNavigate) }
    }
}

private data class MenuEntry(val icon: ImageVector, val label: String, val subtitle: String, val route: String, val color: Color)

@Composable
private fun MenuCard(entries: List<MenuEntry>, onNavigate: (String) -> Unit) {
    AppCard(contentPadding = PaddingValues(6.dp)) {
        Column {
            entries.forEachIndexed { i, e ->
                if (i > 0) HorizontalDivider(Modifier.padding(start = 64.dp, end = 12.dp), color = MaterialTheme.colorScheme.outlineVariant)
                ClickableRow({ onNavigate(e.route) }) {
                    Row(Modifier.padding(horizontal = 10.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconTile(e.icon, e.color, 42.dp)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(e.label, style = MaterialTheme.typography.titleSmall)
                            Text(e.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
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
            GradientSurface(Modifier.fillMaxWidth()) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Avatar(profile?.firstName, profile?.photoUrl, 92.dp,
                        ring = Brush.linearGradient(listOf(Color.White, Color.White.copy(alpha = 0.4f))))
                    Text(profile?.fullName.orEmpty().ifBlank { "Élève" }, style = MaterialTheme.typography.headlineSmall, color = Color.White)
                    Text(
                        listOfNotNull(profile?.className?.takeIf { it.isNotBlank() }, profile?.school?.takeIf { it.isNotBlank() })
                            .joinToString("  ·  "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.85f),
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
                SwitchRow(Icons.Outlined.DarkMode, Color(0xFF6366F1), "Mode sombre", "Thème clair par défaut", dark, vm::setDarkMode)
            }
        }
        item { SectionHeader("Sources") }
        item {
            AppCard {
                SwitchRow(Icons.Outlined.School, Color(0xFF10B981), "Activer Pronote",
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
private fun SwitchRow(icon: ImageVector, color: Color, title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconTile(icon, color, 42.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun LogoutButton(onClick: () -> Unit) {
    val error = LocalStatusColors.current.error
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(error.copy(alpha = 0.10f))
            .clickable(onClick = onClick).padding(vertical = 16.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.AutoMirrored.Outlined.Logout, null, tint = error)
        Spacer(Modifier.width(10.dp))
        Text("Déconnexion", color = error, style = MaterialTheme.typography.titleSmall)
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
