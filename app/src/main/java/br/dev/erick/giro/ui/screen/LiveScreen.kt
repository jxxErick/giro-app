package br.dev.erick.giro.ui.screen

import android.content.res.Configuration
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import br.dev.erick.giro.config.Format
import br.dev.erick.giro.dto.GpsLevel
import br.dev.erick.giro.dto.LiveState
import br.dev.erick.giro.engine.model.mpsToKmh
import br.dev.erick.giro.ui.component.GpsBadge
import br.dev.erick.giro.ui.component.HoldToStopButton
import br.dev.erick.giro.ui.component.Pill
import br.dev.erick.giro.ui.component.StatTile
import br.dev.erick.giro.ui.theme.BigNumber
import br.dev.erick.giro.ui.theme.HugeNumber
import br.dev.erick.giro.ui.theme.Warn
import br.dev.erick.giro.viewmodel.LiveViewModel

/** The ride being recorded: readable at a glance with gloves on (RF10–RF12). */
@Composable
fun LiveScreen(onBack: () -> Unit, onFinished: (rideId: Long?) -> Unit) {
    val vm: LiveViewModel = viewModel(factory = LiveViewModel.Factory)
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val view = LocalView.current

    DisposableEffect(state.keepScreenOn) {
        view.keepScreenOn = state.keepScreenOn
        onDispose { view.keepScreenOn = false }
    }
    LaunchedEffect(state.finishedRideId) {
        val id = state.finishedRideId ?: return@LaunchedEffect
        if (id == 0L) Toast.makeText(context, "Rolê curto demais: nada foi salvo", Toast.LENGTH_LONG).show()
        onFinished(id.takeIf { it > 0 })
    }
    LaunchedEffect(state.recording.active, state.stopping, state.finishedRideId) {
        // Opened from an old notification after the ride ended
        if (!state.recording.active && !state.stopping && state.finishedRideId == null) onBack()
    }
    state.recording.error?.let { error ->
        AlertDialog(
            onDismissRequest = vm::dismissError,
            title = { Text("Problema no GPS") },
            text = { Text(error) },
            confirmButton = { TextButton(onClick = vm::dismissError) { Text("Ok") } },
        )
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp)) {
            Header(state, onBack)
            if (landscape) {
                Row(Modifier.weight(1f).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Speed(state, Modifier.weight(1f))
                    Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.SpaceEvenly) {
                        Stats(state)
                        Controls(state, vm)
                    }
                }
            } else {
                Speed(state, Modifier.weight(1f).fillMaxWidth())
                Stats(state)
                Spacer(Modifier.height(24.dp))
                Controls(state, vm)
            }
        }
    }
}

@Composable
private fun Header(state: LiveState, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Voltar ao início") }
        Column(Modifier.weight(1f)) {
            Text(state.recording.bikeName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            GpsBadge(state.recording.gps)
        }
        if (state.recording.replay) Pill("Simulado", MaterialTheme.colorScheme.tertiary)
    }
}

@Composable
private fun Speed(state: LiveState, modifier: Modifier) {
    val rec = state.recording
    Box(modifier, contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            when {
                rec.paused -> Pill("Pausado", Warn)
                rec.stats.autoPaused -> Pill("Parado: o tempo em movimento não conta", MaterialTheme.colorScheme.onSurfaceVariant)
                else -> Spacer(Modifier.height(26.dp))
            }
            Text(
                if (rec.gps.level != GpsLevel.NONE) Format.speed(rec.stats.speedMps.mpsToKmh()) else "--",
                style = HugeNumber.copy(fontSize = 140.sp, lineHeight = 140.sp),
                textAlign = TextAlign.Center,
            )
            Text("km/h", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Stats(state: LiveState) {
    val stats = state.recording.stats
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(Modifier.fillMaxWidth()) {
            BigStat("Distância", Format.km(stats.distanceM), "km", Modifier.weight(1f))
            if (state.autoPause) {
                BigStat("Em movimento", Format.clock((stats.movingTimeS * 1000).toLong()), null, Modifier.weight(1f))
            } else {
                BigStat("Tempo", Format.clock(state.recording.elapsedMs), null, Modifier.weight(1f))
            }
        }
        Row(Modifier.fillMaxWidth()) {
            StatTile("Média em movimento", Format.speed(stats.avgMovingSpeedMps.mpsToKmh()), Modifier.weight(1f), unit = "km/h")
            StatTile("Máxima", Format.speed(stats.maxSpeedMps.mpsToKmh()), Modifier.weight(1f), unit = "km/h")
        }
    }
}

@Composable
private fun BigStat(label: String, value: String, unit: String?, modifier: Modifier) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, style = BigNumber)
            if (unit != null) {
                Text(
                    " $unit",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun Controls(state: LiveState, vm: LiveViewModel) {
    val paused = state.recording.paused
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.Top,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            FilledTonalButton(onClick = if (paused) vm::resume else vm::pause, modifier = Modifier.size(88.dp)) {
                Icon(
                    if (paused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                    contentDescription = if (paused) "Continuar" else "Pausar",
                    modifier = Modifier.size(40.dp),
                )
            }
            Text(
                if (paused) "Continuar" else "Pausar",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
        HoldToStopButton(onStop = vm::stop)
    }
}
