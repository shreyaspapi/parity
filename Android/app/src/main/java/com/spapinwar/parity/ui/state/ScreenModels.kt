package com.spapinwar.parity.ui.state

import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.spapinwar.parity.R
import com.spapinwar.parity.data.DashboardData
import com.spapinwar.parity.data.DemoData
import com.spapinwar.parity.data.DockerContainer
import com.spapinwar.parity.data.GraphQLClient
import com.spapinwar.parity.data.NotificationImportanceFilter
import com.spapinwar.parity.data.NotificationListType
import com.spapinwar.parity.data.NotificationPayload
import com.spapinwar.parity.data.ParityError
import com.spapinwar.parity.data.SavedServer
import com.spapinwar.parity.data.ServerAddress
import com.spapinwar.parity.data.SessionState
import com.spapinwar.parity.data.Storage
import com.spapinwar.parity.data.UnraidCredentials
import com.spapinwar.parity.data.VirtualMachine
import kotlin.coroutines.cancellation.CancellationException

/** Runs [block], rethrowing cancellation so callers never swallow it with the error state. */
private inline fun <T> attempt(block: () -> T): Result<T> = try {
    Result.success(block())
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    Result.failure(e)
}

class SessionModel(private val storage: Storage, private val graphQL: GraphQLClient) {
    var state by mutableStateOf(SessionState.LOADING)
        private set
    var activeServerName by mutableStateOf<String?>(null)
        private set
    var activeServerUrl by mutableStateOf<String?>(null)
        private set
    var isDemoMode by mutableStateOf(false)
        private set
    var error by mutableStateOf<Throwable?>(null)
    var isWorking by mutableStateOf(false)
        private set

    /** Bumped whenever the signed-in server changes, so per-session screen state is rebuilt. */
    var generation by mutableIntStateOf(0)
        private set

    suspend fun restoreSession() {
        if (state != SessionState.LOADING) return
        if (storage.isDemoMode()) {
            signInDemo()
            return
        }
        val server = storage.activeServer()
        val credentials = server?.let { attempt { storage.credentials(it) }.getOrNull() }
        if (server == null || credentials == null) {
            state = SessionState.SIGNED_OUT
            return
        }
        signIn(server, credentials)
    }

    suspend fun login(serverUrl: String, apiKey: String, allowsSelfSignedCertificate: Boolean) {
        error = null
        val url = ServerAddress.normalize(serverUrl)
        val key = apiKey.trim()
        if (url.isEmpty()) {
            error = ParityError.NoServerAddress()
            return
        }
        if (key.isEmpty()) {
            error = ParityError.NoApiKey()
            return
        }
        isWorking = true
        try {
            val credentials = UnraidCredentials(url, key, allowsSelfSignedCertificate)
            attempt {
                graphQL.validate(credentials)
                val server = SavedServer(
                    name = ServerAddress.host(url) ?: DEFAULT_SERVER_NAME,
                    serverURL = url,
                    allowsSelfSignedCertificate = allowsSelfSignedCertificate,
                )
                storage.addServer(server, key, makeActive = true)
                storage.setDemoMode(false)
                signIn(server, credentials)
            }.onFailure { error = it }
        } finally {
            isWorking = false
        }
    }

    suspend fun enableDemoMode() {
        error = null
        isWorking = false
        storage.setDemoMode(true)
        signInDemo()
    }

    suspend fun logout() {
        error = null
        storage.clearSession()
        graphQL.credentials = null
        activeServerName = null
        activeServerUrl = null
        isDemoMode = false
        state = SessionState.SIGNED_OUT
        generation++
    }

    suspend fun switchServer(server: SavedServer) {
        val credentials = storage.credentials(server)
        graphQL.validate(credentials)
        storage.setActiveServerId(server.id)
        storage.setDemoMode(false)
        storage.saveLastDashboard(null)
        signIn(server, credentials)
    }

    suspend fun addServer(server: SavedServer, apiKey: String) {
        val credentials = UnraidCredentials(server.serverURL, apiKey, server.allowsSelfSignedCertificate)
        graphQL.validate(credentials)
        val makeActive = storage.servers().isEmpty() || storage.activeServerId() == null
        storage.addServer(server, apiKey, makeActive)
        if (makeActive) {
            storage.setDemoMode(false)
            signIn(server, credentials)
        }
    }

    private fun signIn(server: SavedServer, credentials: UnraidCredentials) {
        graphQL.credentials = credentials
        activeServerName = server.name
        activeServerUrl = server.serverURL
        isDemoMode = false
        state = SessionState.SIGNED_IN
        generation++
    }

    private fun signInDemo() {
        graphQL.credentials = null
        activeServerName = null
        activeServerUrl = null
        isDemoMode = true
        state = SessionState.SIGNED_IN
        generation++
    }

    companion object {
        const val DEFAULT_SERVER_NAME = "Unraid Server"
    }
}

class DashboardModel(
    private val graphQL: GraphQLClient,
    private val storage: Storage,
    private val isDemo: Boolean,
) {
    var dashboard by mutableStateOf<DashboardData?>(null)
        private set
    var isLoading by mutableStateOf(false)
        private set
    var error by mutableStateOf<Throwable?>(null)
    var cpuHistory by mutableStateOf<List<Double>>(emptyList())
        private set
    var memoryHistory by mutableStateOf<List<Double>>(emptyList())
        private set
    var isChangingArray by mutableStateOf(false)
        private set

    suspend fun load() {
        if (isDemo) {
            update(DemoData.dashboard)
            error = null
            return
        }
        isLoading = true
        try {
            attempt { graphQL.dashboard() }
                .onSuccess {
                    update(it)
                    error = null
                    attempt { storage.saveLastDashboard(it) }
                }
                .onFailure {
                    if (dashboard == null) dashboard = attempt { storage.lastDashboard() }.getOrNull()
                    error = it
                }
        } finally {
            isLoading = false
        }
    }

    suspend fun setArrayStarted(started: Boolean) {
        if (isDemo) return
        isChangingArray = true
        try {
            attempt { if (started) graphQL.startArray() else graphQL.stopArray() }
                .onSuccess { load() }
                .onFailure { error = it }
        } finally {
            isChangingArray = false
        }
    }

    private fun update(data: DashboardData) {
        dashboard = data
        data.metrics?.cpu?.percentTotal?.let { cpuHistory = (cpuHistory + it / 100).takeLast(HISTORY) }
        data.metrics?.memory?.percentTotal?.let { memoryHistory = (memoryHistory + it / 100).takeLast(HISTORY) }
    }

    private companion object {
        const val HISTORY = 12
    }
}

class DockerModel(private val graphQL: GraphQLClient, private val isDemo: Boolean) {
    var containers by mutableStateOf<List<DockerContainer>>(emptyList())
        private set
    var isLoading by mutableStateOf(false)
        private set
    var hasLoaded by mutableStateOf(false)
        private set
    var error by mutableStateOf<Throwable?>(null)

    @get:StringRes
    var actionMessage by mutableStateOf<Int?>(null)
    var busy by mutableStateOf<Set<String>>(emptySet())
        private set

    /** Incremented when an action finishes, to trigger a success haptic. */
    var completed by mutableIntStateOf(0)
        private set

    suspend fun load() {
        if (isDemo) {
            containers = DemoData.dockerContainers
            error = null
            hasLoaded = true
            return
        }
        isLoading = true
        try {
            attempt { graphQL.dockerContainers() }
                .onSuccess { containers = it; error = null }
                .onFailure { error = it }
        } finally {
            isLoading = false
            hasLoaded = true
        }
    }

    /** Runs start (true) / stop (false) steps in order; stop then start is a restart. */
    suspend fun perform(container: DockerContainer, steps: List<Boolean>) {
        if (isDemo) {
            actionMessage = R.string.native_demoDockerDisabled
            return
        }
        busy = busy + container.id
        var failed = false
        try {
            for (running in steps) {
                error = null
                attempt { if (running) graphQL.startContainer(container.id) else graphQL.stopContainer(container.id) }
                    .onFailure { error = it; failed = true }
                if (failed) break
            }
            load()
        } finally {
            busy = busy - container.id
        }
        if (!failed && error == null) completed++
    }
}

class VmsModel(private val graphQL: GraphQLClient, private val isDemo: Boolean) {
    var vms by mutableStateOf<List<VirtualMachine>>(emptyList())
        private set
    var isLoading by mutableStateOf(false)
        private set
    var hasLoaded by mutableStateOf(false)
        private set
    var error by mutableStateOf<Throwable?>(null)

    @get:StringRes
    var actionMessage by mutableStateOf<Int?>(null)
    var busy by mutableStateOf<Set<String>>(emptySet())
        private set
    var completed by mutableIntStateOf(0)
        private set

    suspend fun load() {
        if (isDemo) {
            vms = DemoData.virtualMachines
            error = null
            hasLoaded = true
            return
        }
        isLoading = true
        try {
            attempt { graphQL.virtualMachines() }
                .onSuccess { vms = it; error = null }
                .onFailure { error = it }
        } finally {
            isLoading = false
            hasLoaded = true
        }
    }

    suspend fun setRunning(running: Boolean, vm: VirtualMachine) {
        if (isDemo) {
            actionMessage = R.string.native_demoVMDisabled
            return
        }
        busy = busy + vm.id
        var failed = false
        try {
            error = null
            attempt { if (running) graphQL.startVM(vm.id) else graphQL.stopVM(vm.id) }
                .onFailure { error = it; failed = true }
            load()
        } finally {
            busy = busy - vm.id
        }
        if (!failed && error == null) completed++
    }
}

class NotificationsModel(private val graphQL: GraphQLClient, private val isDemo: Boolean) {
    var payload by mutableStateOf<NotificationPayload?>(null)
        private set
    var selectedType by mutableStateOf(NotificationListType.UNREAD)
    var importanceFilter by mutableStateOf(NotificationImportanceFilter.ALL)
    var isLoading by mutableStateOf(false)
        private set
    var error by mutableStateOf<Throwable?>(null)

    suspend fun load() {
        if (isDemo) {
            payload = filteredDemoPayload()
            error = null
            return
        }
        isLoading = true
        try {
            val type = selectedType
            val importance = importanceFilter
            attempt { graphQL.notifications(type, importance) }
                .onSuccess {
                    // Ignore a late response for a filter the user has already changed.
                    if (type == selectedType && importance == importanceFilter) {
                        payload = it
                        error = null
                    }
                }
                .onFailure { error = it }
        } finally {
            isLoading = false
        }
    }

    private fun filteredDemoPayload(): NotificationPayload {
        val raw = DemoData.notifications
        val list = raw.list.filter { item ->
            item.type == selectedType.raw &&
                (importanceFilter == NotificationImportanceFilter.ALL || item.importance == importanceFilter.raw)
        }
        return NotificationPayload(raw.overview, list)
    }
}

class ServersModel(private val storage: Storage, private val session: SessionModel) {
    var servers by mutableStateOf<List<SavedServer>>(emptyList())
        private set
    var activeServerId by mutableStateOf<String?>(null)
        private set
    var error by mutableStateOf<Throwable?>(null)
    var isWorking by mutableStateOf(false)
        private set

    suspend fun reload() {
        servers = storage.servers()
        activeServerId = storage.activeServerId()
    }

    /** Returns true when the server was validated and saved. */
    suspend fun addServer(name: String, serverUrl: String, apiKey: String, allowsSelfSignedCertificate: Boolean): Boolean {
        error = null
        val url = ServerAddress.normalize(serverUrl)
        val key = apiKey.trim()
        if (url.isEmpty()) {
            error = ParityError.NoServerAddress()
            return false
        }
        if (key.isEmpty()) {
            error = ParityError.NoApiKey()
            return false
        }
        val server = SavedServer(
            name = name.trim().ifEmpty { ServerAddress.host(url) ?: SessionModel.DEFAULT_SERVER_NAME },
            serverURL = url,
            allowsSelfSignedCertificate = allowsSelfSignedCertificate,
        )
        isWorking = true
        return try {
            attempt { session.addServer(server, key) }
                .onSuccess { reload() }
                .onFailure { error = it }
                .isSuccess
        } finally {
            isWorking = false
        }
    }

    suspend fun makeActive(server: SavedServer) {
        error = null
        isWorking = true
        try {
            attempt { session.switchServer(server) }
                .onSuccess { reload() }
                .onFailure { error = it }
        } finally {
            isWorking = false
        }
    }

    suspend fun remove(server: SavedServer) {
        attempt {
            val wasActive = activeServerId == server.id
            storage.removeServer(server.id)
            if (wasActive) session.logout()
            reload()
        }.onFailure { error = it }
    }
}
