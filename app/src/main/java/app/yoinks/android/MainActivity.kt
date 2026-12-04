package app.yoinks.android

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.yoinks.android.core.common.SharedLinkBus
import app.yoinks.android.core.util.UrlParser
import app.yoinks.android.ui.AppViewModel
import app.yoinks.android.ui.navigation.UniDownNavHost
import app.yoinks.android.ui.theme.UniDownTheme
import app.yoinks.android.ui.theme.isDark
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.MutableStateFlow
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var sharedLinks: SharedLinkBus

    private val appViewModel: AppViewModel by viewModels()

    /** Tab requested by an intent (notification tap, shared link). */
    private val requestedTab = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) handleIntent(intent)

        setContent {
            val settings by appViewModel.settings.collectAsStateWithLifecycle()
            val dark = settings.themeMode.isDark()
            // Status/navigation bar icons follow the app's theme, not the system's.
            DisposableEffect(dark) {
                val style = if (dark) SystemBarStyle.dark(Color.TRANSPARENT)
                else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose { }
            }
            UniDownTheme(themeMode = settings.themeMode, dynamicColor = settings.dynamicColor) {
                val tab by requestedTab.collectAsStateWithLifecycle()
                UniDownNavHost(requestedTab = tab, onTabHandled = { requestedTab.value = null })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        when (intent?.action) {
            Intent.ACTION_SEND -> {
                val text = intent.getStringExtra(Intent.EXTRA_TEXT) ?: intent.getStringExtra(Intent.EXTRA_SUBJECT)
                if (UrlParser.extract(text) != null) {
                    sharedLinks.post(text!!)
                    requestedTab.value = TAB_HOME
                }
            }
            Intent.ACTION_VIEW -> intent.dataString?.let {
                sharedLinks.post(it)
                requestedTab.value = TAB_HOME
            }
            ACTION_SHOW_DOWNLOADS -> requestedTab.value = TAB_DOWNLOADS
        }
    }

    companion object {
        const val ACTION_SHOW_DOWNLOADS = "app.yoinks.android.action.SHOW_DOWNLOADS"
        const val TAB_HOME = "home"
        const val TAB_DOWNLOADS = "downloads"
    }
}
