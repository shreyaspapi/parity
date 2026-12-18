package com.spapinwar.parity.ui.screens

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spapinwar.parity.R
import com.spapinwar.parity.data.VirtualMachine
import com.spapinwar.parity.ui.components.CardDivider
import com.spapinwar.parity.ui.components.CenteredProgress
import com.spapinwar.parity.ui.components.DemoBanner
import com.spapinwar.parity.ui.components.EmptyState
import com.spapinwar.parity.ui.components.EntityRow
import com.spapinwar.parity.ui.components.ErrorBanner
import com.spapinwar.parity.ui.components.HeroCaption
import com.spapinwar.parity.ui.components.HeroCard
import com.spapinwar.parity.ui.components.ParityCard
import com.spapinwar.parity.ui.components.RoundActionButton
import com.spapinwar.parity.ui.components.ScreenScroll
import com.spapinwar.parity.ui.components.errorText
import com.spapinwar.parity.ui.state.VmsModel
import com.spapinwar.parity.ui.theme.HeroGradients
import com.spapinwar.parity.ui.theme.Parity
import kotlinx.coroutines.launch

@Composable
fun VmsScreen(model: VmsModel, isDemo: Boolean, pollingSeconds: Int) {
    AutoRefresh(pollingSeconds) { model.load() }
    SuccessHaptic(model.completed)
    val scope = rememberCoroutineScope()
    val vms = model.vms
    val running = vms.count { it.isRunning }

    Scaffold(
        topBar = { ParityTopBar(stringResource(R.string.vms_title)) },
        containerColor = Parity.colors.screen,
        contentWindowInsets = WindowInsets(0),
    ) { padding ->
        ScreenScroll(Modifier.padding(padding), onRefresh = { model.load() }) {
            if (isDemo) DemoBanner(stringResource(R.string.dashboard_demoModeSubtext))

            if (vms.isNotEmpty()) {
                HeroCard(HeroGradients.purple) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HeroCount(stringResource(R.string.vms_poweredOn), running)
                        HeroCount(stringResource(R.string.vms_poweredOff), vms.size - running)
                        HeroCount(stringResource(R.string.common_total), vms.size)
                    }
                }
            }

            if (vms.isEmpty()) {
                if (!model.hasLoaded || model.isLoading) {
                    CenteredProgress()
                } else {
                    EmptyState(Icons.Rounded.DesktopWindows, stringResource(R.string.vms_noVMs))
                }
            } else {
                ParityCard {
                    vms.forEachIndexed { index, vm ->
                        if (index > 0) CardDivider(inset = 64.dp)
                        VmRow(vm, busy = vm.id in model.busy) { start -> scope.launch { model.setRunning(start, vm) } }
                    }
                }
            }

            model.actionMessage?.let { DemoBanner(stringResource(it)) }
            model.error?.let { ErrorBanner(errorText(it)) }
        }
    }
}

@Composable
private fun RowScope.HeroCount(label: String, value: Int) {
    Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        HeroCaption(label)
        Text("$value", fontSize = 30.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold, color = Color.White)
    }
}

@Composable
private fun VmRow(vm: VirtualMachine, busy: Boolean, onSetRunning: (Boolean) -> Unit) {
    var menuOpen by remember { mutableStateOf(false) }
    val startLabel = stringResource(R.string.vms_start)
    val stopLabel = stringResource(R.string.vms_stop)
    Box {
        EntityRow(
            title = vm.displayName,
            subtitle = stringResource(if (vm.isRunning) R.string.vms_running else R.string.vms_stopped),
            isOn = vm.isRunning,
            dimmed = !vm.isRunning,
            modifier = Modifier.combinedClickable(
                onClick = { if (!busy) menuOpen = true },
                onLongClick = { if (!busy) menuOpen = true },
            ),
            leading = { VmTile(vm) },
            trailing = {
                RoundActionButton(
                    icon = if (vm.isRunning) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                    label = if (vm.isRunning) stopLabel else startLabel,
                    busy = busy,
                    onClick = { onSetRunning(!vm.isRunning) },
                )
            },
        )
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }, containerColor = Parity.colors.elevated) {
            if (vm.isRunning) {
                DropdownMenuItem(
                    text = { Text(stopLabel, color = Parity.colors.red) },
                    leadingIcon = { Icon(Icons.Rounded.Stop, null, tint = Parity.colors.red) },
                    onClick = { menuOpen = false; onSetRunning(false) },
                )
            } else {
                DropdownMenuItem(
                    text = { Text(startLabel) },
                    leadingIcon = { Icon(Icons.Rounded.PlayArrow, null) },
                    onClick = { menuOpen = false; onSetRunning(true) },
                )
            }
        }
    }
}
