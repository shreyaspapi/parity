package com.spapinwar.parity.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeveloperBoard
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spapinwar.parity.R
import com.spapinwar.parity.data.ArrayInfo
import com.spapinwar.parity.data.CPUInfo
import com.spapinwar.parity.data.DashboardData
import com.spapinwar.parity.data.Disk
import com.spapinwar.parity.data.MemoryMetrics
import com.spapinwar.parity.ui.ArrayHealth
import com.spapinwar.parity.ui.UnraidFormat
import com.spapinwar.parity.ui.components.CardDivider
import com.spapinwar.parity.ui.components.DemoBanner
import com.spapinwar.parity.ui.components.DiskRow
import com.spapinwar.parity.ui.components.EmptyState
import com.spapinwar.parity.ui.components.EntityRow
import com.spapinwar.parity.ui.components.ErrorBanner
import com.spapinwar.parity.ui.components.HeroCaption
import com.spapinwar.parity.ui.components.HeroCard
import com.spapinwar.parity.ui.components.HeroChip
import com.spapinwar.parity.ui.components.HeroLink
import com.spapinwar.parity.ui.components.HeroStat
import com.spapinwar.parity.ui.components.LoadingState
import com.spapinwar.parity.ui.components.MetricRow
import com.spapinwar.parity.ui.components.MetricTile
import com.spapinwar.parity.ui.components.MonogramTile
import com.spapinwar.parity.ui.components.ParityCard
import com.spapinwar.parity.ui.components.ScreenScroll
import com.spapinwar.parity.ui.components.SectionLabel
import com.spapinwar.parity.ui.components.ShareRow
import com.spapinwar.parity.ui.components.UsageBar
import com.spapinwar.parity.ui.components.errorText
import com.spapinwar.parity.ui.components.formatUptime
import com.spapinwar.parity.ui.components.levelColor
import com.spapinwar.parity.ui.state.DashboardModel
import com.spapinwar.parity.ui.temperatureLevel
import com.spapinwar.parity.ui.theme.HeroGradients
import com.spapinwar.parity.ui.theme.Parity
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun DashboardScreen(
    model: DashboardModel,
    isDemo: Boolean,
    activeServerName: String?,
    pollingSeconds: Int,
    onOpenArray: () -> Unit,
    onOpenDocker: () -> Unit,
    onOpenServers: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    AutoRefresh(pollingSeconds) { model.load() }
    val dashboard = model.dashboard
    val title = dashboard?.vars?.name
        ?: dashboard?.info?.os?.hostname
        ?: activeServerName
        ?: if (isDemo) stringResource(R.string.app_demoServer) else stringResource(R.string.dashboard_title)
    val unraidLabel = stringResource(R.string.native_unraid)
    val uptimeLabel = stringResource(R.string.dashboard_uptime)
    val subtitle = listOfNotNull(
        dashboard?.info?.versions?.core?.unraid?.let { "$unraidLabel $it" },
        formatUptime(dashboard?.info?.os?.uptime)?.let { "$uptimeLabel $it" },
    ).joinToString(" · ")

    Scaffold(
        topBar = {
            ParityTopBar(title = title, subtitle = subtitle) {
                IconButton(onClick = onOpenServers) {
                    Icon(Icons.Rounded.Dns, contentDescription = stringResource(R.string.servers_title))
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Rounded.Settings, contentDescription = stringResource(R.string.settings_title))
                }
            }
        },
        containerColor = Parity.colors.screen,
        contentWindowInsets = WindowInsets(0),
    ) { padding ->
        when {
            dashboard != null -> ScreenScroll(Modifier.padding(padding), onRefresh = { model.load() }) {
                if (isDemo) DemoBanner(stringResource(R.string.dashboard_demoModeSubtext))
                ArrayHero(dashboard.array, onOpenArray)
                MetricsRow(dashboard, model.cpuHistory, model.memoryHistory)
                ContainersSection(dashboard, onOpenDocker)
                SystemSection(dashboard)
                model.error?.let { ErrorBanner(errorText(it)) }
            }
            model.error == null -> LoadingState(stringResource(R.string.loadingMessages_systemInfo), Modifier.padding(padding))
            else -> ScreenScroll(Modifier.padding(padding), onRefresh = { model.load() }) {
                ErrorBanner(errorText(model.error!!))
                EmptyState(Icons.Rounded.Dns, stringResource(R.string.common_noData))
            }
        }
    }
}

@Composable
private fun ArrayHero(array: ArrayInfo?, onOpenArray: () -> Unit) {
    val colors = Parity.colors
    val state = array?.state.orEmpty()
    val started = ArrayHealth.isStarted(array)
    val healthy = ArrayHealth.isHealthy(array)
    val capacity = ArrayHealth.capacity(array)
    val total = capacity?.total ?: 0.0
    val usedFraction = if (total > 0) (capacity?.used ?: 0.0) / total else null
    val arrayDisksLabel = stringResource(R.string.dashboard_arrayDisks)
    val ofLabel = stringResource(R.string.dashboard_of)

    HeroCard(if (started) HeroGradients.blue else HeroGradients.graphite) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            HeroCaption(
                listOf(stringResource(R.string.dashboard_array), state).filter { it.isNotEmpty() }.joinToString(" · "),
                Modifier.weight(1f),
            )
            HeroChip(
                text = stringResource(if (healthy) R.string.native_healthy else R.string.native_attention),
                icon = if (healthy) Icons.Rounded.Verified else Icons.Rounded.Warning,
                tint = if (healthy) colors.green else colors.orange,
            )
        }
        UnraidFormat.sizeKilobytes(capacity?.free)?.let { free ->
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(free, fontSize = 44.sp, lineHeight = 48.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)
                Text(
                    stringResource(R.string.dashboard_free).lowercase(),
                    modifier = Modifier.padding(bottom = 8.dp),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White.copy(alpha = 0.7f),
                )
            }
        }
        val diskCount = array?.disks?.size ?: 0
        val detail = listOfNotNull(
            UnraidFormat.sizeKilobytes(total)?.let { "$ofLabel $it" },
            if (diskCount > 0) "$diskCount ${arrayDisksLabel.lowercase()}" else null,
        ).joinToString(" · ")
        if (detail.isNotEmpty()) {
            Text(detail, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.7f))
        }
        if (usedFraction != null) {
            UsageBar(
                usedFraction,
                tint = Color.White,
                track = Color.White.copy(alpha = 0.22f),
                height = 8.dp,
                modifier = Modifier.padding(vertical = 4.dp),
            )
        }
        Row(Modifier.padding(top = 2.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HeroStat(stringResource(R.string.dashboard_used), usedFraction?.let { UnraidFormat.percent(it * 100) } ?: "-")
            HeroStat(stringResource(R.string.dashboard_cacheDrives), "${array?.caches?.size ?: 0}")
            HeroStat(
                stringResource(R.string.native_hottest),
                ArrayHealth.hottest(array)?.let { UnraidFormat.temperature(it) } ?: "-",
            )
        }
        Box(Modifier.padding(top = 6.dp)) {
            HeroLink(stringResource(R.string.native_arrayDetails), onOpenArray)
        }
    }
}

@Composable
private fun MetricsRow(dashboard: DashboardData, cpuHistory: List<Double>, memoryHistory: List<Double>) {
    val colors = Parity.colors
    val cpu = dashboard.metrics?.cpu?.percentTotal
    val memory = dashboard.metrics?.memory?.percentTotal
    val hottest = ArrayHealth.hottest(dashboard.array)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        MetricTile(
            title = stringResource(R.string.dashboard_cpu),
            icon = Icons.Rounded.DeveloperBoard,
            tint = colors.blue,
            value = cpu?.roundToInt()?.toString() ?: "-",
            unit = "%",
            detail = cpuDetail(dashboard.info?.cpu),
            history = cpuHistory,
        )
        MetricTile(
            title = stringResource(R.string.dashboard_ram),
            icon = Icons.Rounded.Memory,
            tint = colors.purple,
            value = memory?.roundToInt()?.toString() ?: "-",
            unit = "%",
            detail = memoryDetail(dashboard.metrics?.memory),
            history = memoryHistory,
        )
        MetricTile(
            title = stringResource(R.string.native_hottest),
            icon = Icons.Rounded.Thermostat,
            tint = hottest?.let { levelColor(temperatureLevel(it)) } ?: colors.orange,
            value = hottest?.roundToInt()?.toString() ?: "-",
            unit = "°",
            detail = ArrayHealth.hottestDiskName(dashboard.array)?.let(UnraidFormat::diskName),
            history = ArrayHealth.temperatures(dashboard.array).map { it / 70 },
        )
    }
}

private fun cpuDetail(cpu: CPUInfo?): String? {
    val cores = cpu?.cores ?: return null
    return cpu.threads?.let { "${cores}C / ${it}T" } ?: "${cores}C"
}

private fun memoryDetail(memory: MemoryMetrics?): String? {
    val total = memory?.total?.doubleValue?.takeIf { it > 0 } ?: return null
    val used = memory.used?.doubleValue ?: (total * (memory.percentTotal ?: 0.0) / 100)
    return "${UnraidFormat.size(used)} / ${UnraidFormat.size(total)}"
}

@Composable
private fun ContainersSection(dashboard: DashboardData, onOpenDocker: () -> Unit) {
    val containers = dashboard.docker?.containers.orEmpty()
    if (containers.isEmpty()) return
    val running = containers.filter { it.isRunning }
    SectionLabel(
        stringResource(R.string.docker_containers),
        "${running.size}/${containers.size} ${stringResource(R.string.docker_running).lowercase()}",
    )
    ParityCard {
        running.take(4).forEachIndexed { index, item ->
            if (index > 0) CardDivider(inset = 64.dp)
            EntityRow(
                title = item.displayName,
                subtitle = item.status ?: item.state,
                isOn = true,
                leading = { MonogramTile(item.displayName, size = 36.dp) },
            )
        }
        if (running.isNotEmpty()) CardDivider()
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenDocker)
                .padding(horizontal = 16.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.native_allContainers),
                Modifier.weight(1f),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = Parity.colors.tertiaryText,
            )
        }
    }
}

@Composable
private fun SystemSection(dashboard: DashboardData) {
    val info = dashboard.info ?: return
    val rows = buildList {
        add(stringResource(R.string.dashboard_processor) to (info.cpu?.brand ?: "-"))
        listOfNotNull(info.baseboard?.manufacturer, info.baseboard?.model).joinToString(" ").takeIf { it.isNotEmpty() }
            ?.let { add(stringResource(R.string.dashboard_motherboard) to it) }
        dashboard.metrics?.memory?.total?.doubleValue?.let {
            add(stringResource(R.string.dashboard_totalRam) to UnraidFormat.size(it))
        }
        add(stringResource(R.string.native_hostname) to (info.os?.hostname ?: "-"))
    }
    SectionLabel(stringResource(R.string.dashboard_systemOverview))
    ParityCard {
        rows.forEachIndexed { index, (title, value) ->
            if (index > 0) CardDivider()
            MetricRow(title, value)
        }
    }
}

// region Array detail

private enum class ArraySegment { DISKS, CACHE, SHARES }

@Composable
fun ArrayDetailScreen(model: DashboardModel, isDemo: Boolean, pollingSeconds: Int, onBack: () -> Unit) {
    AutoRefresh(pollingSeconds) { model.load() }
    val scope = rememberCoroutineScope()
    var segment by rememberSaveable { mutableStateOf(ArraySegment.DISKS) }
    var confirmingStop by rememberSaveable { mutableStateOf(false) }
    val array = model.dashboard?.array
    val state = array?.state.orEmpty()

    Scaffold(
        topBar = {
            ParityTopBar(
                title = stringResource(R.string.native_array),
                subtitle = state.takeIf { it.isNotEmpty() }?.let(UnraidFormat::capitalized),
                onBack = onBack,
            )
        },
        containerColor = Parity.colors.screen,
        contentWindowInsets = WindowInsets(0),
    ) { padding ->
        ScreenScroll(Modifier.padding(padding), onRefresh = { model.load() }) {
            val labels = listOf(
                stringResource(R.string.dashboard_arrayDisks),
                stringResource(R.string.dashboard_cacheDrives),
                stringResource(R.string.dashboard_shares),
            )
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
                ArraySegment.entries.forEachIndexed { index, item ->
                    SegmentedButton(
                        selected = segment == item,
                        onClick = { segment = item },
                        shape = SegmentedButtonDefaults.itemShape(index, ArraySegment.entries.size),
                        icon = {},
                        label = { Text(labels[index], maxLines = 1) },
                    )
                }
            }

            StatusHero(
                array = array,
                isDemo = isDemo,
                busy = model.isChangingArray,
                onStart = { scope.launch { model.setArrayStarted(true) } },
                onStop = { confirmingStop = true },
            )

            when (segment) {
                ArraySegment.DISKS -> {
                    val capacity = array?.capacity?.kilobytes
                    SectionLabel(
                        labels[0],
                        listOfNotNull(UnraidFormat.sizeKilobytes(capacity?.used), UnraidFormat.sizeKilobytes(capacity?.total))
                            .joinToString(" / ")
                            .takeIf { it.isNotEmpty() },
                    )
                    DiskCard(array?.disks.orEmpty())
                }
                ArraySegment.CACHE -> {
                    SectionLabel(labels[1])
                    DiskCard(array?.caches.orEmpty() + listOfNotNull(array?.boot))
                }
                ArraySegment.SHARES -> {
                    SectionLabel(labels[2])
                    val shares = model.dashboard?.shares.orEmpty()
                    if (shares.isEmpty()) {
                        EmptyState(Icons.Rounded.Folder, stringResource(R.string.common_noData))
                    } else {
                        ParityCard {
                            shares.forEachIndexed { index, share ->
                                if (index > 0) CardDivider(inset = 60.dp)
                                ShareRow(share)
                            }
                        }
                    }
                }
            }
            model.error?.let { ErrorBanner(errorText(it)) }
        }
    }

    if (confirmingStop) {
        AlertDialog(
            onDismissRequest = { confirmingStop = false },
            title = { Text(stringResource(R.string.dashboard_stopArrayTitle)) },
            text = { Text(stringResource(R.string.dashboard_stopArrayMessage)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmingStop = false
                        scope.launch { model.setArrayStarted(false) }
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = Parity.colors.red),
                ) { Text(stringResource(R.string.dashboard_stopArrayTitle)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmingStop = false }) { Text(stringResource(R.string.common_cancel)) }
            },
        )
    }
}

@Composable
private fun StatusHero(array: ArrayInfo?, isDemo: Boolean, busy: Boolean, onStart: () -> Unit, onStop: () -> Unit) {
    val colors = Parity.colors
    val state = array?.state.orEmpty()
    val started = ArrayHealth.isStarted(array)
    val healthy = ArrayHealth.isHealthy(array)
    val diskCount = (array?.disks?.size ?: 0) + (array?.caches?.size ?: 0)
    val gradient = when {
        !started -> HeroGradients.graphite
        healthy -> HeroGradients.green
        else -> HeroGradients.orange
    }
    HeroCard(gradient) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            HeroCaption(stringResource(R.string.dashboard_arrayStatus), Modifier.weight(1f))
            ArrayHealth.hottest(array)?.let {
                Text(
                    "${stringResource(R.string.native_hottest)} ${UnraidFormat.temperature(it)}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White.copy(alpha = 0.8f),
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(
                when {
                    !started -> Icons.Rounded.PauseCircle
                    healthy -> Icons.Rounded.CheckCircle
                    else -> Icons.Rounded.Warning
                },
                contentDescription = null,
                modifier = Modifier.size(30.dp),
                tint = when {
                    !started -> Color.White.copy(alpha = 0.8f)
                    healthy -> colors.green
                    else -> colors.orange
                },
            )
            Text(
                if (state.isEmpty()) "-" else UnraidFormat.capitalized(state),
                fontSize = 34.sp,
                lineHeight = 38.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
            )
        }
        Text(
            "$diskCount ${stringResource(R.string.dashboard_arrayDisks).lowercase()} · " +
                stringResource(if (healthy) R.string.native_healthy else R.string.native_attention),
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.75f),
        )
        Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            HeroButton(
                stringResource(R.string.dashboard_start).let(UnraidFormat::capitalized),
                enabled = !isDemo && !started && !busy,
                onClick = onStart,
                modifier = Modifier.weight(1f),
            )
            HeroButton(
                stringResource(R.string.dashboard_stop).let(UnraidFormat::capitalized),
                enabled = !isDemo && started && !busy,
                onClick = onStop,
                modifier = Modifier.weight(1f),
            )
        }
        if (busy) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(Modifier.size(22.dp), color = Color.White, strokeWidth = 2.5.dp)
            }
        }
    }
}

@Composable
private fun HeroButton(text: String, enabled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.White.copy(alpha = 0.2f),
            contentColor = Color.White,
            disabledContainerColor = Color.White.copy(alpha = 0.08f),
            disabledContentColor = Color.White.copy(alpha = 0.4f),
        ),
    ) { Text(text, fontWeight = FontWeight.SemiBold) }
}

@Composable
private fun DiskCard(disks: List<Disk>) {
    if (disks.isEmpty()) {
        EmptyState(Icons.Rounded.Storage, stringResource(R.string.common_noData))
        return
    }
    ParityCard {
        disks.forEachIndexed { index, disk ->
            if (index > 0) CardDivider(inset = 60.dp)
            DiskRow(disk)
        }
    }
}

// endregion
