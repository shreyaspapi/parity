package com.spapinwar.parity.ui.screens

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.spapinwar.parity.R
import com.spapinwar.parity.ui.UnraidFormat
import com.spapinwar.parity.ui.components.CardDivider
import com.spapinwar.parity.ui.components.DiskRow
import com.spapinwar.parity.ui.components.EmptyState
import com.spapinwar.parity.ui.components.EntityRow
import com.spapinwar.parity.ui.components.MonogramTile
import com.spapinwar.parity.ui.components.ParityCard
import com.spapinwar.parity.ui.components.ScreenScroll
import com.spapinwar.parity.ui.components.SectionLabel
import com.spapinwar.parity.ui.components.ShareRow
import com.spapinwar.parity.ui.state.DashboardModel
import com.spapinwar.parity.ui.state.VmsModel
import com.spapinwar.parity.ui.theme.Parity
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

@Composable
fun SearchScreen(dashboard: DashboardModel, vms: VmsModel, initialQuery: String) {
    var query by rememberSaveable { mutableStateOf(initialQuery) }
    val focusManager = LocalFocusManager.current
    LaunchedEffect(Unit) {
        coroutineScope {
            val a = async { dashboard.load() }
            val b = async { vms.load() }
            a.await()
            b.await()
        }
    }

    val term = query.trim()
    fun matches(text: String?) = text != null && text.contains(term, ignoreCase = true)
    val data = dashboard.dashboard
    val containers = if (term.isEmpty()) emptyList() else
        data?.docker?.containers.orEmpty().filter { matches(it.displayName) || matches(it.image) }
    val machines = if (term.isEmpty()) emptyList() else vms.vms.filter { matches(it.displayName) }
    val shares = if (term.isEmpty()) emptyList() else
        data?.shares.orEmpty().filter { matches(it.name) || matches(it.comment) }
    val disks = if (term.isEmpty()) emptyList() else
        (data?.array?.disks.orEmpty() + data?.array?.caches.orEmpty())
            .filter { matches(it.name) || matches(UnraidFormat.diskName(it.name)) || matches(it.device) }

    Scaffold(
        topBar = { ParityTopBar(stringResource(R.string.common_search)) },
        containerColor = Parity.colors.screen,
        contentWindowInsets = WindowInsets(0),
    ) { padding ->
        ScreenScroll(Modifier.padding(padding)) {
            TextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(stringResource(R.string.native_searchPrompt), maxLines = 1) },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.common_close))
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Parity.colors.card,
                    unfocusedContainerColor = Parity.colors.card,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
            )

            when {
                term.isEmpty() -> EmptyState(
                    Icons.Rounded.Search,
                    stringResource(R.string.common_search),
                    Modifier.padding(top = 40.dp),
                    description = stringResource(R.string.native_searchPrompt),
                )
                containers.isEmpty() && machines.isEmpty() && shares.isEmpty() && disks.isEmpty() -> EmptyState(
                    Icons.Rounded.Search,
                    stringResource(R.string.android_noResults, term),
                    modifier = Modifier.padding(top = 40.dp),
                )
                else -> {
                    if (containers.isNotEmpty()) {
                        SectionLabel(stringResource(R.string.docker_containers))
                        ParityCard {
                            containers.forEachIndexed { index, item ->
                                if (index > 0) CardDivider(inset = 64.dp)
                                EntityRow(
                                    title = item.displayName,
                                    subtitle = item.status ?: item.state,
                                    isOn = item.isRunning,
                                    dimmed = !item.isRunning,
                                    leading = { MonogramTile(item.displayName) },
                                )
                            }
                        }
                    }
                    if (machines.isNotEmpty()) {
                        SectionLabel(stringResource(R.string.vms_title))
                        ParityCard {
                            machines.forEachIndexed { index, vm ->
                                if (index > 0) CardDivider(inset = 64.dp)
                                EntityRow(
                                    title = vm.displayName,
                                    subtitle = stringResource(if (vm.isRunning) R.string.vms_running else R.string.vms_stopped),
                                    isOn = vm.isRunning,
                                    dimmed = !vm.isRunning,
                                    leading = { VmTile(vm) },
                                )
                            }
                        }
                    }
                    if (disks.isNotEmpty()) {
                        SectionLabel(stringResource(R.string.dashboard_arrayDisks))
                        ParityCard {
                            disks.forEachIndexed { index, disk ->
                                if (index > 0) CardDivider(inset = 60.dp)
                                DiskRow(disk)
                            }
                        }
                    }
                    if (shares.isNotEmpty()) {
                        SectionLabel(stringResource(R.string.dashboard_shares))
                        ParityCard {
                            shares.forEachIndexed { index, share ->
                                if (index > 0) CardDivider(inset = 60.dp)
                                ShareRow(share)
                            }
                        }
                    }
                }
            }
        }
    }
}
