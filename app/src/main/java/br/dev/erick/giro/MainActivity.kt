package br.dev.erick.giro

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.dev.erick.giro.dto.RecordingMode
import br.dev.erick.giro.ui.navigation.GiroNavHost
import br.dev.erick.giro.ui.navigation.Routes
import br.dev.erick.giro.ui.theme.GiroTheme
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {

    /** Route asked by the recording notification, consumed by the nav host. */
    private val pendingRoute = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Light paper behind the bars, so the clock and the buttons are drawn dark even when the phone is in dark mode
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        handle(intent)
        val container = (application as GiroApp).container
        setContent {
            val settings by container.settings.settings.collectAsStateWithLifecycle(initialValue = null)
            val current = settings ?: return@setContent
            GiroTheme {
                val start = remember { if (current.onboardingDone) Routes.HOME else Routes.ONBOARDING }
                GiroNavHost(startDestination = start, pendingRoute = pendingRoute)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_OPEN_LIVE, false) != true) return
        val recording = (application as GiroApp).container.recording.state.value
        if (recording.active) pendingRoute.value = if (recording.mode == RecordingMode.DRAG) Routes.DRAG else Routes.LIVE
    }

    companion object {
        const val EXTRA_OPEN_LIVE = "open_live"
    }
}
