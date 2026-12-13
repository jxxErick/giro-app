package br.dev.erick.giro.ui.screen

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import br.dev.erick.giro.config.Format
import br.dev.erick.giro.model.ThemeMode
import br.dev.erick.giro.ui.component.ChoiceRow
import br.dev.erick.giro.ui.component.GiroTopBar
import br.dev.erick.giro.ui.component.NavRow
import br.dev.erick.giro.ui.component.SectionTitle
import br.dev.erick.giro.ui.component.SliderRow
import br.dev.erick.giro.ui.component.SwitchRow
import br.dev.erick.giro.viewmodel.SettingsViewModel
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenDragMetrics: () -> Unit,
    backup: @Composable () -> Unit = {},
) {
    val vm: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory)
    val settings by vm.state.collectAsStateWithLifecycle()
    val s = settings ?: return

    Scaffold(topBar = { GiroTopBar("Ajustes", onBack = onBack) }) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 32.dp),
        ) {
            Section("Gravação")
            SwitchRow("Voz", s.voiceEnabled, { v -> vm.update { it.copy(voiceEnabled = v) } }, "Fala a distância, a média e o tempo durante o rolê")
            if (s.voiceEnabled) {
                ChoiceRow(
                    "Falar a cada",
                    listOf(1, 2, 5, 10),
                    s.voiceEveryKm,
                    { "$it km" },
                    { v -> vm.update { it.copy(voiceEveryKm = v) } },
                )
            }
            SwitchRow(
                "Pausa automática",
                s.autoPause,
                { v -> vm.update { it.copy(autoPause = v) } },
                "O relógio da tela ao vivo conta só o tempo em movimento",
            )
            SwitchRow("Manter a tela ligada", s.keepScreenOn, { v -> vm.update { it.copy(keepScreenOn = v) } }, "Na tela ao vivo e na arrancada")

            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Section("Arrancada")
            SwitchRow(
                "Rollout de 1 pé",
                s.rollout,
                { v -> vm.update { it.copy(rollout = v) } },
                "Desconta os primeiros 30 cm, como fazem as revistas e as pistas. Deixa o tempo menor.",
            )
            NavRow("Métricas medidas", s.dragMetrics.joinToString(" · ") { Format.metric(it) }, onOpenDragMetrics)
            SliderRow(
                "Precisão de velocidade aceita",
                s.speedAccDoubtfulMps.toFloat(),
                0.5f..2.0f,
                steps = 5,
                format = { "±${Format.decimal(it.toDouble(), 2)} m/s" },
                onChange = { v -> vm.update { it.copy(speedAccDoubtfulMps = (v * 4).roundToInt() / 4.0) } },
                subtitle = "Acima disso a tentativa fica \"duvidosa\" e não vale recorde",
            )
            SliderRow(
                "Satélites mínimos",
                s.satellitesDoubtful.toFloat(),
                4f..10f,
                steps = 5,
                format = { it.roundToInt().toString() },
                onChange = { v -> vm.update { it.copy(satellitesDoubtful = v.roundToInt()) } },
            )
            SliderRow(
                "Descida máxima",
                s.maxDownhillPct.toFloat(),
                0.5f..3f,
                steps = 4,
                format = { "${Format.decimal(it.toDouble(), 1)}%" },
                onChange = { v -> vm.update { it.copy(maxDownhillPct = (v * 2).roundToInt() / 2.0) } },
                subtitle = "Ladeira abaixo ajuda; acima disso a tentativa fica duvidosa",
            )

            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Section("Aparência")
            ChoiceRow(
                "Tema",
                ThemeMode.entries,
                s.theme,
                {
                    when (it) {
                        ThemeMode.DARK -> "Escuro"
                        ThemeMode.LIGHT -> "Claro"
                        ThemeMode.SYSTEM -> "Do sistema"
                    }
                },
                { v -> vm.update { it.copy(theme = v) } },
            )

            backup()

            if (vm.debug) {
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                Section("Teste (só no APK de debug)")
                ChoiceRow(
                    "Simular o GPS",
                    listOf<String?>(null) + vm.replayFiles,
                    s.replayFile,
                    { it ?: "GPS real" },
                    { v -> vm.update { it.copy(replayFile = v) } },
                    "Toca um rolê gravado no lugar do GPS",
                )
                ChoiceRow(
                    "Velocidade da simulação",
                    listOf(1, 5, 20),
                    s.replaySpeedUp,
                    { "${it}x" },
                    { v -> vm.update { it.copy(replaySpeedUp = v) } },
                )
            }

            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Text(
                "Giro ${vm.version} · seus dados ficam só neste celular",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}

@Composable
private fun Section(title: String) {
    SectionTitle(title, Modifier.padding(horizontal = 16.dp))
}
