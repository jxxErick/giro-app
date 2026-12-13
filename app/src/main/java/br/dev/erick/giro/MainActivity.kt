package br.dev.erick.giro

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import br.dev.erick.giro.ui.navigation.GiroNavHost
import br.dev.erick.giro.ui.theme.GiroTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GiroTheme {
                GiroNavHost()
            }
        }
    }
}
