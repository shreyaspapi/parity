package com.spapinwar.parity.ui.screens

import android.app.Activity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.spapinwar.parity.AppContainer
import com.spapinwar.parity.BuildConfig
import com.spapinwar.parity.R
import com.spapinwar.parity.data.AppLocale
import com.spapinwar.parity.data.AppTheme
import com.spapinwar.parity.data.SavedServer
import com.spapinwar.parity.ui.components.CardDivider
import com.spapinwar.parity.ui.components.CardTextField
import com.spapinwar.parity.ui.components.ChoiceDialog
import com.spapinwar.parity.ui.components.EmptyState
import com.spapinwar.parity.ui.components.ErrorBanner
import com.spapinwar.parity.ui.components.FootnoteText
import com.spapinwar.parity.ui.components.IconTile
import com.spapinwar.parity.ui.components.NavigationRow
import com.spapinwar.parity.ui.components.ParityCard
import com.spapinwar.parity.ui.components.ScreenScroll
import com.spapinwar.parity.ui.components.SectionLabel
import com.spapinwar.parity.ui.components.StatusDot
import com.spapinwar.parity.ui.components.SwitchRow
import com.spapinwar.parity.ui.components.errorText
import com.spapinwar.parity.ui.state.ServersModel
import com.spapinwar.parity.ui.theme.Parity
import kotlinx.coroutines.launch

private const val PRIVACY_URL = "https://github.com/shreyaspapi/parity/blob/main/PRIVACY_POLICY.md"
private const val PLAY_LISTING_URL = "https://play.google.com/store/apps/details?id=com.spapinwar.parity"

private enum class SettingsDialog { THEME, LANGUAGE, POLLING, LOGOUT }

@Composable
fun SettingsScreen(container: AppContainer, onClose: () -> Unit, onOpenServers: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val session = container.session
    val preferences = container.preferences
    val settings = preferences.settings
    var dialog by rememberSaveable { mutableStateOf<SettingsDialog?>(null) }

    val themeOptions = listOf(
        AppTheme.SYSTEM to stringResource(R.string.settings_automatic),
        AppTheme.LIGHT to stringResource(R.string.settings_light),
        AppTheme.DARK to stringResource(R.string.settings_dark),
    )
    val pollingOptions = listOf(
        3 to stringResource(R.string.native_seconds3),
        5 to stringResource(R.string.native_seconds5),
        10 to stringResource(R.string.native_seconds10),
        15 to stringResource(R.string.native_seconds15),
        30 to stringResource(R.string.native_seconds30),
        60 to stringResource(R.string.native_minute1),
        0 to stringResource(R.string.native_disabled),
    )
    val currentLocale = AppLocale.fromTag(settings.localeTag)
        ?: AppLocale.bestMatch(listOf(LocalConfiguration.current.locales[0].toLanguageTag()))
    val localeOptions = AppLocale.entries.map { it to it.displayName }

    Scaffold(
        topBar = { ParityTopBar(stringResource(R.string.settings_title), onClose = onClose) },
        containerColor = Parity.colors.screen,
    ) { padding ->
        ScreenScroll(Modifier.padding(padding)) {
            ParityCard {
                Row(
                    Modifier.fillMaxWidth().padding(16.dp).semantics(mergeDescendants = true) {},
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    IconTile(Icons.Rounded.Dns, Parity.colors.orange, size = 44.dp)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            session.activeServerName
                                ?: if (session.isDemoMode) stringResource(R.string.app_demoServer)
                                else stringResource(R.string.settings_notConnected),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            StatusDot(session.isDemoMode || session.activeServerName != null)
                            Text(
                                if (session.isDemoMode) stringResource(R.string.native_demoNoConnection)
                                else session.activeServerUrl ?: "-",
                                style = MaterialTheme.typography.bodySmall,
                                color = Parity.colors.secondaryText,
                                maxLines = 1,
                                overflow = TextOverflow.MiddleEllipsis,
                            )
                        }
                    }
                }
                CardDivider()
                NavigationRow(stringResource(R.string.settings_manageSavedServers), onOpenServers)
            }

            SectionLabel(stringResource(R.string.settings_appearance))
            ParityCard {
                NavigationRow(
                    stringResource(R.string.settings_theme),
                    onClick = { dialog = SettingsDialog.THEME },
                    value = themeOptions.first { it.first == settings.theme }.second,
                )
                CardDivider()
                NavigationRow(
                    stringResource(R.string.settings_language),
                    onClick = { dialog = SettingsDialog.LANGUAGE },
                    value = currentLocale.displayName,
                )
            }

            SectionLabel(stringResource(R.string.settings_dataRefresh))
            ParityCard {
                NavigationRow(
                    stringResource(R.string.settings_pollingFrequency),
                    onClick = { dialog = SettingsDialog.POLLING },
                    value = pollingOptions.firstOrNull { it.first == settings.pollingSeconds }?.second,
                )
            }
            FootnoteText(stringResource(R.string.settings_howOftenRefreshData))

            SectionLabel(stringResource(R.string.settings_about))
            ParityCard {
                NavigationRow(
                    stringResource(R.string.native_privacyPolicy),
                    onClick = { context.openLink(PRIVACY_URL) },
                    icon = Icons.Rounded.PrivacyTip,
                    trailingIcon = Icons.AutoMirrored.Rounded.OpenInNew,
                )
                CardDivider(inset = 52.dp)
                NavigationRow(
                    stringResource(R.string.native_rateApp),
                    onClick = { context.openLink(PLAY_LISTING_URL) },
                    icon = Icons.Rounded.Star,
                    trailingIcon = Icons.AutoMirrored.Rounded.OpenInNew,
                )
                CardDivider(inset = 52.dp)
                NavigationRow(
                    stringResource(R.string.settings_version),
                    onClick = {},
                    value = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                    trailingIcon = null,
                )
            }

            Box(Modifier.padding(top = 10.dp)) {
                ParityCard {
                    NavigationRow(
                        stringResource(R.string.settings_logout),
                        onClick = { dialog = SettingsDialog.LOGOUT },
                        trailingIcon = null,
                        titleColor = Parity.colors.red,
                    )
                }
            }
        }
    }

    when (dialog) {
        SettingsDialog.THEME -> ChoiceDialog(
            title = stringResource(R.string.settings_theme),
            options = themeOptions,
            selected = settings.theme,
            onSelect = { theme ->
                dialog = null
                preferences.update { it.copy(theme = theme) }
            },
            onDismiss = { dialog = null },
        )
        SettingsDialog.LANGUAGE -> ChoiceDialog(
            title = stringResource(R.string.settings_language),
            options = localeOptions,
            selected = currentLocale,
            onSelect = { locale ->
                dialog = null
                if (locale != currentLocale || settings.localeTag == null) {
                    preferences.update { it.copy(localeTag = locale.tag) }
                    (context as? Activity)?.recreate()
                }
            },
            onDismiss = { dialog = null },
        )
        SettingsDialog.POLLING -> ChoiceDialog(
            title = stringResource(R.string.settings_pollingFrequency),
            options = pollingOptions,
            selected = settings.pollingSeconds,
            onSelect = { seconds ->
                dialog = null
                preferences.update { it.copy(pollingSeconds = seconds) }
            },
            onDismiss = { dialog = null },
        )
        SettingsDialog.LOGOUT -> AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text(stringResource(R.string.settings_logoutConfirm)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        dialog = null
                        scope.launch { session.logout() }
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = Parity.colors.red),
                ) { Text(stringResource(R.string.settings_logout)) }
            },
            dismissButton = {
                TextButton(onClick = { dialog = null }) { Text(stringResource(R.string.common_cancel)) }
            },
        )
        null -> Unit
    }
}

// region Servers

@Composable
fun ServersScreen(model: ServersModel, onBack: () -> Unit, onAddServer: () -> Unit) {
    val scope = rememberCoroutineScope()
    var removing by remember { mutableStateOf<SavedServer?>(null) }
    LaunchedEffect(Unit) { model.reload() }
    val colors = Parity.colors
    val tints = listOf(colors.orange, colors.indigo, colors.teal, colors.purple, colors.pink, colors.green)

    Scaffold(
        topBar = {
            ParityTopBar(stringResource(R.string.servers_title), onBack = onBack) {
                IconButton(onClick = onAddServer) {
                    Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.servers_addServer))
                }
            }
        },
        containerColor = colors.screen,
    ) { padding ->
        ScreenScroll(Modifier.padding(padding)) {
            if (model.servers.isEmpty()) {
                EmptyState(Icons.Rounded.Dns, stringResource(R.string.servers_noSavedServers))
            } else {
                ParityCard {
                    model.servers.forEachIndexed { index, server ->
                        if (index > 0) CardDivider(inset = 72.dp)
                        val isActive = model.activeServerId == server.id
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !isActive && !model.isWorking) {
                                    scope.launch { model.makeActive(server) }
                                }
                                .padding(start = 16.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            IconTile(Icons.Rounded.Dns, tints[index % tints.size], size = 44.dp)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(server.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                                Text(
                                    server.serverURL,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.secondaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.MiddleEllipsis,
                                )
                            }
                            if (isActive) {
                                Icon(
                                    Icons.Rounded.Check,
                                    contentDescription = stringResource(R.string.settings_activeServer),
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                            IconButton(onClick = { removing = server }) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = stringResource(R.string.servers_remove),
                                    tint = colors.secondaryText,
                                )
                            }
                        }
                    }
                }
                FootnoteText(stringResource(R.string.android_serversFooter), icon = Icons.Rounded.Lock)
            }
            if (model.isWorking) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(28.dp))
                }
            }
            model.error?.let { ErrorBanner(errorText(it)) }
        }
    }

    removing?.let { server ->
        AlertDialog(
            onDismissRequest = { removing = null },
            title = { Text(stringResource(R.string.servers_removeServerTitle)) },
            text = { Text("${server.name}\n\n${stringResource(R.string.servers_removeServerConfirm)}") },
            confirmButton = {
                TextButton(
                    onClick = {
                        removing = null
                        scope.launch { model.remove(server) }
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.red),
                ) { Text(stringResource(R.string.servers_remove)) }
            },
            dismissButton = {
                TextButton(onClick = { removing = null }) { Text(stringResource(R.string.common_cancel)) }
            },
        )
    }
}

@Composable
fun AddServerScreen(model: ServersModel, onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    var name by rememberSaveable { mutableStateOf("") }
    var serverUrl by rememberSaveable { mutableStateOf("") }
    var apiKey by remember { mutableStateOf("") }
    var selfSigned by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { model.error = null }
    val canSave = serverUrl.isNotBlank() && apiKey.isNotBlank() && !model.isWorking
    val save: () -> Unit = {
        if (canSave) {
            scope.launch {
                if (model.addServer(name, serverUrl, apiKey, selfSigned)) onClose()
            }
        }
    }

    Scaffold(
        topBar = {
            ParityTopBar(stringResource(R.string.servers_addNewServer), onClose = onClose) {
                if (model.isWorking) {
                    CircularProgressIndicator(Modifier.padding(12.dp).size(24.dp), strokeWidth = 2.5.dp)
                } else {
                    IconButton(onClick = save, enabled = canSave) {
                        Icon(Icons.Rounded.Check, contentDescription = stringResource(R.string.common_save))
                    }
                }
            }
        },
        containerColor = Parity.colors.screen,
    ) { padding ->
        ScreenScroll(Modifier.padding(padding)) {
            ParityCard {
                CardTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = stringResource(R.string.servers_name),
                    placeholder = stringResource(R.string.servers_namePlaceholder),
                )
                CardDivider()
                CardTextField(
                    value = serverUrl,
                    onValueChange = { serverUrl = it },
                    label = stringResource(R.string.servers_serverUrl),
                    placeholder = stringResource(R.string.servers_serverUrlPlaceholder),
                    keyboardType = KeyboardType.Uri,
                )
                CardDivider()
                CardTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = stringResource(R.string.servers_apiKey),
                    placeholder = stringResource(R.string.servers_apiKeyPlaceholder),
                    secret = true,
                    imeAction = ImeAction.Done,
                    onImeAction = save,
                )
            }
            ParityCard {
                SwitchRow(stringResource(R.string.native_allowSelfSignedCertificate), selfSigned) { selfSigned = it }
            }
            FootnoteText(stringResource(R.string.native_sslLoginHint))
            model.error?.let { ErrorBanner(errorText(it)) }
        }
    }
}

// endregion
