package com.moneole.hub.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.width
import androidx.compose.ui.graphics.Color
import com.moneole.hub.ui.components.GradientSurface
import com.moneole.hub.ui.components.SegmentedPill
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moneole.hub.data.remote.EdConfig
import com.moneole.hub.domain.SchoolSource
import com.moneole.hub.ui.components.AppCard
import com.moneole.hub.ui.components.PrimaryButton
import com.moneole.hub.ui.theme.LocalStatusColors
import com.moneole.hub.viewmodel.LoginViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(vm: LoginViewModel, onLoggedIn: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val status = LocalStatusColors.current

    LaunchedEffect(state.loggedIn) { if (state.loggedIn) onLoggedIn() }
    LightStatusBarIcons()

    GradientSurface(Modifier.fillMaxSize(), shape = RoundedCornerShape(0.dp)) {
    Box(
        Modifier.fillMaxSize().systemBarsPadding().displayCutoutPadding().imePadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            Modifier.widthIn(max = 480.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Spacer(Modifier.height(24.dp))
            Box(
                Modifier.size(72.dp).clip(RoundedCornerShape(24.dp)).background(Color.White.copy(alpha = 0.16f))
                    .border(1.dp, Color.White.copy(alpha = 0.3f), RoundedCornerShape(24.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.School, null, tint = Color.White, modifier = Modifier.size(38.dp))
            }
            Text("Mon Ecole Hub", style = MaterialTheme.typography.displaySmall, color = Color.White)
            Text(
                "Tes notes, devoirs et emploi du temps, au même endroit. Connecte-toi avec ton propre compte.",
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White.copy(alpha = 0.85f),
            )
            Spacer(Modifier.height(4.dp))

            AppCard(contentPadding = PaddingValues(20.dp)) {
                AnimatedContent(
                    targetState = state.source,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "loginForm",
                ) { source ->
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (state.pronoteEnabled) {
                            SegmentedPill(
                                listOf(SchoolSource.ECOLEDIRECTE to "EcoleDirecte", SchoolSource.PRONOTE to "Pronote"),
                                state.source,
                                vm::setSource,
                            )
                        }
                        when (source) {
                            SchoolSource.ECOLEDIRECTE -> {
                                OutlinedTextField(
                                    value = state.identifiant,
                                    onValueChange = vm::setIdentifiant,
                                    label = { Text("Identifiant EcoleDirecte") },
                                    leadingIcon = { Icon(Icons.Outlined.Person, null) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(16.dp),
                                )
                                PasswordField(
                                    value = state.password,
                                    onChange = vm::setPassword,
                                    label = "Mot de passe",
                                    visible = state.passwordVisible,
                                    onToggle = vm::togglePasswordVisible,
                                    onDone = vm::submit,
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(checked = state.remember, onCheckedChange = vm::setRemember)
                                    Text(
                                        "Rester connecté (identifiants chiffrés sur cet appareil)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            SchoolSource.PRONOTE -> {
                                OutlinedTextField(
                                    value = state.pronoteUrl,
                                    onValueChange = vm::setPronoteUrl,
                                    label = { Text("URL de l'ENT ou du Pronote") },
                                    placeholder = { Text("https://xxxx.index-education.net/pronote/") },
                                    leadingIcon = { Icon(Icons.Outlined.Link, null) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next),
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(16.dp),
                                )
                                OutlinedTextField(
                                    value = state.pronoteUser,
                                    onValueChange = vm::setPronoteUser,
                                    label = { Text("Identifiant Pronote") },
                                    leadingIcon = { Icon(Icons.Outlined.Person, null) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(16.dp),
                                )
                                PasswordField(
                                    value = state.pronotePassword,
                                    onChange = vm::setPronotePassword,
                                    label = "Mot de passe Pronote",
                                    visible = state.passwordVisible,
                                    onToggle = vm::togglePasswordVisible,
                                    onDone = vm::submit,
                                )
                                OutlinedButton(
                                    onClick = vm::testPronote,
                                    enabled = !state.loading,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(16.dp),
                                ) { Text("Tester la connexion") }
                                Text(
                                    "Module Pronote : connexion directe (sans ENT). Les données Pronote ne sont pas encore affichées.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            if (state.loading) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Color.White, trackColor = Color.White.copy(alpha = 0.2f))
            state.error?.let { MessageBox(it, status.error) }
            state.info?.let { MessageBox(it, status.success) }

            PrimaryButton(
                text = if (state.loading) "Connexion…" else "Se connecter",
                onClick = vm::submit,
                enabled = state.canSubmit,
            )
            if (state.source == SchoolSource.ECOLEDIRECTE) {
                TextButton(
                    onClick = {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(EdConfig.FORGOT_PASSWORD_URL)))
                    },
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) { Text("Mot de passe oublié ?", color = Color.White) }
            }
            Text(
                "Tes identifiants ne sont envoyés qu'au serveur officiel EcoleDirecte ou Pronote. Aucune publicité, aucun suivi.",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.7f),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    }

    state.doubleAuth?.let { da ->
        AlertDialog(
            onDismissRequest = vm::dismissDoubleAuth,
            title = { Text("Vérification EcoleDirecte") },
            text = {
                Column(
                    Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(da.question, style = MaterialTheme.typography.bodyMedium)
                    da.choices.forEach { c ->
                        OutlinedButton(
                            onClick = { vm.answerDoubleAuth(c) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                        ) { Text(c.label) }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = vm::dismissDoubleAuth) { Text("Annuler") } },
        )
    }
}

@Composable
private fun MessageBox(text: String, color: Color) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).clip(RoundedCornerShape(50)).background(color))
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = color)
    }
}

@Composable
private fun PasswordField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    visible: Boolean,
    onToggle: () -> Unit,
    onDone: () -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        leadingIcon = { Icon(Icons.Outlined.Lock, null) },
        trailingIcon = {
            IconButton(onClick = onToggle) {
                Icon(
                    if (visible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                    contentDescription = if (visible) "Masquer le mot de passe" else "Afficher le mot de passe",
                )
            }
        },
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
    )
}
