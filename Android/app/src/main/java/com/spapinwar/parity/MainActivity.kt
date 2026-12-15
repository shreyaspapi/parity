package com.spapinwar.parity

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.ui.res.stringResource
import com.spapinwar.parity.data.AppLocale
import com.spapinwar.parity.data.AppTheme
import com.spapinwar.parity.data.SessionState
import com.spapinwar.parity.ui.components.LoadingState
import com.spapinwar.parity.ui.screens.AppTab
import com.spapinwar.parity.ui.screens.LaunchOptions
import com.spapinwar.parity.ui.screens.MainScreen
import com.spapinwar.parity.ui.screens.WelcomeScreen
import com.spapinwar.parity.ui.theme.ParityTheme
import java.util.Locale

class MainActivity : ComponentActivity() {

    /** Applies the in-app language choice before any resources are loaded. */
    override fun attachBaseContext(newBase: Context) {
        val locale = AppLocale.fromTag(newBase.appContainer.preferences.settings.localeTag)?.locale
        if (locale == null) {
            super.attachBaseContext(newBase)
            return
        }
        Locale.setDefault(locale)
        val config = Configuration(newBase.resources.configuration)
        config.setLocale(locale)
        config.setLayoutDirection(locale)
        super.attachBaseContext(newBase.createConfigurationContext(config))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = appContainer
        val launch = launchOptions()

        setContent {
            val theme = container.preferences.settings.theme
            val dark = when (theme) {
                AppTheme.SYSTEM -> isSystemInDarkTheme()
                AppTheme.LIGHT -> false
                AppTheme.DARK -> true
            }
            DisposableEffect(dark) {
                val style = if (dark) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose {}
            }
            ParityTheme(dark = dark) {
                ParityRoot(container, launch)
            }
        }
    }

    private fun launchOptions(): LaunchOptions? {
        if (!BuildConfig.DEBUG) return null
        val extras = intent?.extras ?: return null
        if (!extras.getBoolean(EXTRA_DEMO, false)) return null
        return LaunchOptions(
            tab = extras.getString(EXTRA_TAB)
                ?.let { value -> AppTab.entries.firstOrNull { it.name.equals(value, ignoreCase = true) } }
                ?: AppTab.DASHBOARD,
            route = extras.getString(EXTRA_ROUTE),
            search = extras.getString(EXTRA_SEARCH).orEmpty(),
        )
    }

    companion object {
        const val EXTRA_DEMO = "parity.demo"
        const val EXTRA_TAB = "parity.tab"
        const val EXTRA_ROUTE = "parity.route"
        const val EXTRA_SEARCH = "parity.search"
    }
}

@Composable
private fun ParityRoot(container: AppContainer, launch: LaunchOptions?) {
    val session = container.session
    LaunchedEffect(Unit) {
        // Debug builds can open straight into demo mode for screenshots (see Android/README.md).
        if (launch != null) session.enableDemoMode() else session.restoreSession()
    }
    when (session.state) {
        SessionState.LOADING -> LoadingState(stringResource(R.string.common_loading))
        SessionState.SIGNED_OUT -> WelcomeScreen(session)
        SessionState.SIGNED_IN -> key(session.generation) {
            MainScreen(container, launch ?: LaunchOptions())
        }
    }
}
