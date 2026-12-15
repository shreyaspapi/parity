package com.spapinwar.parity.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DesktopWindows
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.spapinwar.parity.AppContainer
import com.spapinwar.parity.R
import com.spapinwar.parity.ui.state.DashboardModel
import com.spapinwar.parity.ui.state.DockerModel
import com.spapinwar.parity.ui.state.NotificationsModel
import com.spapinwar.parity.ui.state.ServersModel
import com.spapinwar.parity.ui.state.VmsModel
import com.spapinwar.parity.ui.theme.Parity

enum class AppTab { DASHBOARD, DOCKER, VMS, ALERTS, SEARCH }

/** Full-screen pages shown over the tabs (the iOS sheets). */
enum class Overlay { SETTINGS, SERVERS, ADD_SERVER }

/** Debug-only launch options for screenshots, e.g. `--es parity.tab docker --es parity.route array`. */
data class LaunchOptions(
    val tab: AppTab = AppTab.DASHBOARD,
    val route: String? = null,
    val search: String = "",
)

private data class TabItem(val tab: AppTab, val label: Int, val selectedIcon: ImageVector, val icon: ImageVector)

private val tabs = listOf(
    TabItem(AppTab.DASHBOARD, R.string.dashboard_title, Icons.Rounded.Speed, Icons.Outlined.Speed),
    TabItem(AppTab.DOCKER, R.string.docker_title, Icons.Rounded.Inventory2, Icons.Outlined.Inventory2),
    TabItem(AppTab.VMS, R.string.native_tabVMs, Icons.Rounded.DesktopWindows, Icons.Outlined.DesktopWindows),
    TabItem(AppTab.ALERTS, R.string.notifications_alerts, Icons.Rounded.Notifications, Icons.Outlined.Notifications),
    TabItem(AppTab.SEARCH, R.string.common_search, Icons.Rounded.Search, Icons.Rounded.Search),
)

@Composable
fun MainScreen(container: AppContainer, launch: LaunchOptions) {
    val session = container.session
    val isDemo = session.isDemoMode
    val pollingSeconds = container.preferences.settings.pollingSeconds

    // One set of screen models per signed-in session (the caller keys this composable by session generation).
    val dashboard = remember { DashboardModel(container.graphQL, container.storage, isDemo) }
    val docker = remember { DockerModel(container.graphQL, isDemo) }
    val vms = remember { VmsModel(container.graphQL, isDemo) }
    val notifications = remember { NotificationsModel(container.graphQL, isDemo) }
    val servers = remember { ServersModel(container.storage, session) }

    var tab by rememberSaveable { mutableStateOf(launch.tab) }
    var showArray by rememberSaveable { mutableStateOf(launch.route == "array") }
    val overlays = remember {
        mutableStateListOf<Overlay>().apply {
            when (launch.route) {
                "settings" -> add(Overlay.SETTINGS)
                "servers" -> add(Overlay.SERVERS)
            }
        }
    }
    fun push(overlay: Overlay) = overlays.add(overlay)
    fun pop() {
        if (overlays.isNotEmpty()) overlays.removeAt(overlays.lastIndex)
    }

    BackHandler(enabled = overlays.isNotEmpty()) { pop() }
    BackHandler(enabled = overlays.isEmpty() && tab == AppTab.DASHBOARD && showArray) { showArray = false }
    BackHandler(enabled = overlays.isEmpty() && tab != AppTab.DASHBOARD) { tab = AppTab.DASHBOARD }

    Box(Modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalScreenActive provides overlays.isEmpty()) {
            Scaffold(
                containerColor = Parity.colors.screen,
                contentWindowInsets = WindowInsets(0),
                bottomBar = {
                    NavigationBar(containerColor = Parity.colors.card) {
                        tabs.forEach { item ->
                            val selected = tab == item.tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    if (selected && item.tab == AppTab.DASHBOARD) showArray = false
                                    tab = item.tab
                                },
                                icon = { Icon(if (selected) item.selectedIcon else item.icon, contentDescription = null) },
                                label = { Text(stringResource(item.label), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            )
                        }
                    }
                },
            ) { padding ->
                Box(Modifier.padding(padding)) {
                    when (tab) {
                        AppTab.DASHBOARD -> if (showArray) {
                            ArrayDetailScreen(dashboard, isDemo, pollingSeconds, onBack = { showArray = false })
                        } else {
                            DashboardScreen(
                                model = dashboard,
                                isDemo = isDemo,
                                activeServerName = session.activeServerName,
                                pollingSeconds = pollingSeconds,
                                onOpenArray = { showArray = true },
                                onOpenDocker = { tab = AppTab.DOCKER },
                                onOpenServers = { push(Overlay.SERVERS) },
                                onOpenSettings = { push(Overlay.SETTINGS) },
                            )
                        }
                        AppTab.DOCKER -> DockerScreen(docker, isDemo, pollingSeconds)
                        AppTab.VMS -> VmsScreen(vms, isDemo, pollingSeconds)
                        AppTab.ALERTS -> AlertsScreen(notifications, isDemo, session.activeServerUrl, pollingSeconds)
                        AppTab.SEARCH -> SearchScreen(dashboard, vms, launch.search)
                    }
                }
            }
        }

        overlays.lastOrNull()?.let { overlay ->
            Surface(Modifier.fillMaxSize(), color = Parity.colors.screen) {
                when (overlay) {
                    Overlay.SETTINGS -> SettingsScreen(
                        container = container,
                        onClose = ::pop,
                        onOpenServers = { push(Overlay.SERVERS) },
                    )
                    Overlay.SERVERS -> ServersScreen(servers, onBack = ::pop, onAddServer = { push(Overlay.ADD_SERVER) })
                    Overlay.ADD_SERVER -> AddServerScreen(servers, onClose = ::pop)
                }
            }
        }
    }
}
