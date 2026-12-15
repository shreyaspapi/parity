package com.spapinwar.parity.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.spapinwar.parity.R
import com.spapinwar.parity.data.DockerContainer
import com.spapinwar.parity.data.VirtualMachine
import com.spapinwar.parity.ui.components.CardDivider
import com.spapinwar.parity.ui.components.CenteredProgress
import com.spapinwar.parity.ui.components.DemoBanner
import com.spapinwar.parity.ui.components.EmptyState
import com.spapinwar.parity.ui.components.EntityRow
import com.spapinwar.parity.ui.components.ErrorBanner
import com.spapinwar.parity.ui.components.IconTile
import com.spapinwar.parity.ui.components.MonogramTile
import com.spapinwar.parity.ui.components.ParityCard
import com.spapinwar.parity.ui.components.RoundActionButton
import com.spapinwar.parity.ui.components.ScreenScroll
import com.spapinwar.parity.ui.components.errorText
import com.spapinwar.parity.ui.components.tileColor
import com.spapinwar.parity.ui.state.DockerModel
import com.spapinwar.parity.ui.theme.Parity
import kotlinx.coroutines.launch

private enum class RunFilter { ALL, RUNNING, STOPPED }

/** Plays a confirm haptic each time [completed] increases. */
@Composable
fun SuccessHaptic(completed: Int) {
    val haptic = LocalHapticFeedback.current
    LaunchedEffect(completed) {
        if (completed > 0) haptic.performHapticFeedback(HapticFeedbackType.Confirm)
    }
}

@Composable
fun DockerScreen(model: DockerModel, isDemo: Boolean, pollingSeconds: Int) {
    AutoRefresh(pollingSeconds) { model.load() }
    SuccessHaptic(model.completed)
    val scope = rememberCoroutineScope()
    var filter by rememberSaveable { mutableStateOf(RunFilter.ALL) }
    val containers = model.containers
    val visible = when (filter) {
        RunFilter.ALL -> containers
        RunFilter.RUNNING -> containers.filter { it.isRunning }
        RunFilter.STOPPED -> containers.filterNot { it.isRunning }
    }
    val runningCount = containers.count { it.isRunning }
    val runningLabel = stringResource(R.string.docker_running)
    val stoppedLabel = stringResource(R.string.docker_stopped)
    val subtitle = if (containers.isEmpty()) null else
        "$runningCount ${runningLabel.lowercase()} · ${containers.size - runningCount} ${stoppedLabel.lowercase()}"

    Scaffold(
        topBar = { ParityTopBar(stringResource(R.string.docker_title), subtitle) },
        containerColor = Parity.colors.screen,
        contentWindowInsets = WindowInsets(0),
    ) { padding ->
        ScreenScroll(Modifier.padding(padding), onRefresh = { model.load() }) {
            if (isDemo) DemoBanner(stringResource(R.string.dashboard_demoModeSubtext))

            val labels = listOf(stringResource(R.string.notifications_all), runningLabel, stoppedLabel)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
                RunFilter.entries.forEachIndexed { index, item ->
                    SegmentedButton(
                        selected = filter == item,
                        onClick = { filter = item },
                        shape = SegmentedButtonDefaults.itemShape(index, RunFilter.entries.size),
                        icon = {},
                        label = { Text(labels[index], maxLines = 1) },
                    )
                }
            }

            if (visible.isEmpty()) {
                if (!model.hasLoaded || model.isLoading) {
                    CenteredProgress()
                } else {
                    EmptyState(Icons.Rounded.Inventory2, stringResource(R.string.docker_noContainers))
                }
            } else {
                ParityCard {
                    visible.forEachIndexed { index, item ->
                        if (index > 0) CardDivider(inset = 64.dp)
                        ContainerRow(
                            item = item,
                            busy = item.id in model.busy,
                            onAction = { steps -> scope.launch { model.perform(item, steps) } },
                        )
                    }
                }
            }

            model.actionMessage?.let { DemoBanner(stringResource(it)) }
            model.error?.let { ErrorBanner(errorText(it)) }
        }
    }
}

/** Row with a start/stop button; long-press opens Restart / Stop / Start. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ContainerRow(item: DockerContainer, busy: Boolean, onAction: (List<Boolean>) -> Unit) {
    var menuOpen by remember { mutableStateOf(false) }
    val startLabel = stringResource(R.string.docker_start)
    val stopLabel = stringResource(R.string.docker_stop)
    Box {
        EntityRow(
            title = item.displayName,
            subtitle = listOfNotNull(item.status ?: item.state, item.image).firstOrNull(),
            isOn = item.isRunning,
            dimmed = !item.isRunning,
            modifier = Modifier.combinedClickable(
                onClick = { if (!busy) menuOpen = true },
                onLongClick = { if (!busy) menuOpen = true },
                onLongClickLabel = stringResource(R.string.docker_restart),
            ),
            leading = { MonogramTile(item.displayName) },
            trailing = {
                RoundActionButton(
                    icon = if (item.isRunning) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                    label = if (item.isRunning) stopLabel else startLabel,
                    busy = busy,
                    onClick = { onAction(listOf(!item.isRunning)) },
                )
            },
        )
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }, containerColor = Parity.colors.elevated) {
            if (item.isRunning) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.docker_restart)) },
                    leadingIcon = { Icon(Icons.Rounded.RestartAlt, null) },
                    onClick = { menuOpen = false; onAction(listOf(false, true)) },
                )
                DropdownMenuItem(
                    text = { Text(stopLabel, color = Parity.colors.red) },
                    leadingIcon = { Icon(Icons.Rounded.Stop, null, tint = Parity.colors.red) },
                    onClick = { menuOpen = false; onAction(listOf(false)) },
                )
            } else {
                DropdownMenuItem(
                    text = { Text(startLabel) },
                    leadingIcon = { Icon(Icons.Rounded.PlayArrow, null) },
                    onClick = { menuOpen = false; onAction(listOf(true)) },
                )
            }
        }
    }
}

/** VM row shared by the VMs and Search screens. */
@Composable
fun VmTile(vm: VirtualMachine) {
    IconTile(Icons.Rounded.DesktopWindows, tileColor(vm.displayName), size = 38.dp)
}
