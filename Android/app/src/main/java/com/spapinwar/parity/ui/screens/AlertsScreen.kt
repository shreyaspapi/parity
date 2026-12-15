package com.spapinwar.parity.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.FilterAlt
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.spapinwar.parity.R
import com.spapinwar.parity.data.NotificationImportanceFilter
import com.spapinwar.parity.data.NotificationListType
import com.spapinwar.parity.data.ServerAddress
import com.spapinwar.parity.data.UnraidNotification
import com.spapinwar.parity.ui.UnraidFormat
import com.spapinwar.parity.ui.components.CenteredProgress
import com.spapinwar.parity.ui.components.DemoBanner
import com.spapinwar.parity.ui.components.EmptyState
import com.spapinwar.parity.ui.components.ErrorBanner
import com.spapinwar.parity.ui.components.IconTile
import com.spapinwar.parity.ui.components.ScreenScroll
import com.spapinwar.parity.ui.components.errorText
import com.spapinwar.parity.ui.state.NotificationsModel
import com.spapinwar.parity.ui.theme.Parity
import kotlinx.coroutines.launch

private data class ImportanceStyle(val icon: ImageVector, val tint: Color, val label: String)

@Composable
private fun importanceStyle(importance: String?): ImportanceStyle = when (importance?.uppercase()) {
    "ALERT" -> ImportanceStyle(Icons.Rounded.Error, Parity.colors.red, stringResource(R.string.notifications_alerts))
    "WARNING" -> ImportanceStyle(Icons.Rounded.Warning, Parity.colors.orange, stringResource(R.string.notifications_warnings))
    else -> ImportanceStyle(Icons.Rounded.Info, Parity.colors.blue, stringResource(R.string.notifications_info))
}

@Composable
fun AlertsScreen(model: NotificationsModel, isDemo: Boolean, serverUrl: String?, pollingSeconds: Int) {
    AutoRefresh(pollingSeconds) { model.load() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var filterMenuOpen by remember { mutableStateOf(false) }
    val unread = model.payload?.overview?.unread?.total
    val subtitle = unread?.let { "$it ${stringResource(R.string.notifications_unread).lowercase()}" }

    Scaffold(
        topBar = {
            ParityTopBar(stringResource(R.string.notifications_alerts), subtitle) {
                Box {
                    IconButton(onClick = { filterMenuOpen = true }) {
                        Icon(
                            if (model.importanceFilter == NotificationImportanceFilter.ALL) {
                                Icons.Rounded.FilterList
                            } else {
                                Icons.Rounded.FilterAlt
                            },
                            contentDescription = stringResource(R.string.native_importance),
                            tint = if (model.importanceFilter == NotificationImportanceFilter.ALL) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                        )
                    }
                    DropdownMenu(expanded = filterMenuOpen, onDismissRequest = { filterMenuOpen = false }, containerColor = Parity.colors.elevated) {
                        val options = listOf(
                            Triple(NotificationImportanceFilter.ALL, Icons.Rounded.Inbox, R.string.notifications_all),
                            Triple(NotificationImportanceFilter.ALERT, Icons.Rounded.Error, R.string.notifications_alerts),
                            Triple(NotificationImportanceFilter.WARNING, Icons.Rounded.Warning, R.string.notifications_warnings),
                            Triple(NotificationImportanceFilter.INFO, Icons.Rounded.Info, R.string.notifications_info),
                        )
                        options.forEach { (filter, icon, label) ->
                            DropdownMenuItem(
                                text = { Text(stringResource(label)) },
                                leadingIcon = { Icon(icon, null) },
                                trailingIcon = {
                                    if (model.importanceFilter == filter) Icon(Icons.Rounded.Check, null)
                                },
                                onClick = {
                                    filterMenuOpen = false
                                    if (model.importanceFilter != filter) {
                                        model.importanceFilter = filter
                                        scope.launch { model.load() }
                                    }
                                },
                            )
                        }
                    }
                }
            }
        },
        containerColor = Parity.colors.screen,
        contentWindowInsets = WindowInsets(0),
    ) { padding ->
        ScreenScroll(Modifier.padding(padding), onRefresh = { model.load() }) {
            if (isDemo) DemoBanner(stringResource(R.string.dashboard_demoModeSubtext))

            val types = listOf(
                NotificationListType.UNREAD to stringResource(R.string.notifications_unread),
                NotificationListType.ARCHIVE to stringResource(R.string.notifications_archived),
            )
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
                types.forEachIndexed { index, (type, label) ->
                    SegmentedButton(
                        selected = model.selectedType == type,
                        onClick = {
                            if (model.selectedType != type) {
                                model.selectedType = type
                                scope.launch { model.load() }
                            }
                        },
                        shape = SegmentedButtonDefaults.itemShape(index, types.size),
                        icon = {},
                        label = { Text(label, maxLines = 1) },
                    )
                }
            }

            val notifications = model.payload?.list.orEmpty()
            when {
                model.isLoading && model.payload == null -> CenteredProgress()
                notifications.isNotEmpty() -> notifications.forEach { notification ->
                    NotificationCard(notification) {
                        notification.link?.takeIf { it.isNotBlank() }?.let { link ->
                            val url = if (link.startsWith("/")) {
                                serverUrl?.let(ServerAddress::origin)?.let { it + link }
                            } else {
                                link
                            }
                            url?.let(context::openLink)
                        }
                    }
                }
                !model.isLoading -> EmptyState(
                    Icons.Rounded.NotificationsOff,
                    stringResource(R.string.notifications_noNotifications),
                    description = if (model.importanceFilter == NotificationImportanceFilter.ALL) {
                        null
                    } else {
                        stringResource(R.string.notifications_noNotificationsFiltered)
                    },
                )
            }

            model.error?.let { ErrorBanner(errorText(it)) }
        }
    }
}

@Composable
private fun NotificationCard(notification: UnraidNotification, onClick: () -> Unit) {
    val style = importanceStyle(notification.importance)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Parity.colors.card)
            .clickable(enabled = !notification.link.isNullOrBlank(), onClick = onClick)
            .padding(14.dp)
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        IconTile(style.icon, style.tint)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    notification.title ?: notification.subject ?: stringResource(R.string.notifications_title),
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                )
                Text(
                    notification.formattedTimestamp ?: stringResource(R.string.notifications_unknownTime),
                    style = MaterialTheme.typography.bodySmall,
                    color = Parity.colors.secondaryText,
                )
            }
            notification.subject?.let {
                Text(
                    UnraidFormat.notificationSubject(it),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = style.tint,
                )
            }
            notification.description?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = Parity.colors.secondaryText)
            }
        }
    }
}
