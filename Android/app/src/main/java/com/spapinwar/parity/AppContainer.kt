package com.spapinwar.parity

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.spapinwar.parity.data.AppSettings
import com.spapinwar.parity.data.GraphQLClient
import com.spapinwar.parity.data.Storage
import com.spapinwar.parity.ui.state.SessionModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

class ParityApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

val Context.appContainer: AppContainer
    get() = (applicationContext as ParityApplication).container

/** App-wide services, the equivalent of the iOS AppContainer. */
class AppContainer(context: Context) {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val storage = Storage(context)
    val graphQL = GraphQLClient()
    val preferences = Preferences(storage, appScope)
    val session = SessionModel(storage, graphQL)
}

/** Settings held in memory for the UI and written through to DataStore. */
class Preferences(private val storage: Storage, private val scope: CoroutineScope) {
    // Read once at startup: the activity needs the saved language before it inflates anything.
    var settings by mutableStateOf(runBlocking { storage.currentSettings() })
        private set

    fun update(transform: (AppSettings) -> AppSettings) {
        val updated = transform(settings)
        settings = updated
        scope.launch { storage.saveSettings(updated) }
    }
}
