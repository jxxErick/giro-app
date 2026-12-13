package br.dev.erick.giro.ui.screen

import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import br.dev.erick.giro.config.Format
import br.dev.erick.giro.dto.AttemptRow
import br.dev.erick.giro.dto.DragState
import br.dev.erick.giro.dto.GpsLevel
import br.dev.erick.giro.dto.SavedAttempt
import br.dev.erick.giro.engine.model.DragLiveState
import br.dev.erick.giro.engine.model.DragMetric
import br.dev.erick.giro.engine.model.DragPhase
import br.dev.erick.giro.engine.model.DragResult
import br.dev.erick.giro.engine.model.DragRun
import br.dev.erick.giro.engine.model.MetricSummary
import br.dev.erick.giro.service.DeviceService
import br.dev.erick.giro.service.RecordingForegroundService
import br.dev.erick.giro.ui.component.ConfidenceBadge
import br.dev.erick.giro.ui.component.EmptyState
import br.dev.erick.giro.ui.component.GiroCard
import br.dev.erick.giro.ui.component.GiroTopBar
import br.dev.erick.giro.ui.component.GpsBadge
import br.dev.erick.giro.ui.component.HoldToStopButton
import br.dev.erick.giro.ui.component.Pill
import br.dev.erick.giro.ui.component.SectionTitle
import br.dev.erick.giro.ui.component.confidenceLabel
import br.dev.erick.giro.ui.theme.Good
import br.dev.erick.giro.ui.theme.Warn
import br.dev.erick.giro.viewmodel.DragViewModel

@Composable
fun DragScreen(onBack: () -> Unit, onOpenAttempt: (Long) -> Unit, onEditMetrics: () -> Unit, onOpenLive: () -> Unit) {
    val vm: DragViewModel = viewModel(factory = DragViewModel.Factory)
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }

    val start = { vm.start { RecordingForegroundService.start(context) } }
    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result[Manifest.permission.ACCESS_FINE_LOCATION] == true) {
            start()
        } else {
            Toast.makeText(context, "Sem a localização precisa não dá para medir. Libere nas configurações do app.", Toast.LENGTH_LONG).show()
        }
    }
    val requestAndStart = {
        if (vm.needsLocation) {
            val wanted = DeviceService.LOCATION_PERMISSIONS.toList() +
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) listOf(Manifest.permission.POST_NOTIFICATIONS) else emptyList()
            permissions.launch(wanted.toTypedArray())
        } else {
            start()
        }
    }

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            vm.messageShown()
        }
    }
    LaunchedEffect(state.recording.error) {
        state.recording.error?.let {
            snackbar.showSnackbar(it)
            vm.dismissError()
        }
    }

    Scaffold(
        topBar = {
            GiroTopBar("Arrancada", onBack = onBack, actions = {
                if (state.dragActive) GpsBadge(state.recording.gps, Modifier.padding(end = 16.dp))
            })
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                state.loading -> Unit
                !state.warningAccepted -> Warning(vm::acceptWarning, onBack)
                state.rideActive -> EmptyState(
                    "Tem um rolê gravando",
                    "Termine o rolê para usar o modo arrancada.",
                    action = { Button(onClick = onOpenLive) { Text("Abrir o rolê") } },
                )
                else -> Session(state, requestAndStart, vm::stop, onOpenAttempt, onEditMetrics)
            }
        }
    }
}

/** RF37: shown once, before the first session. */
@Composable
private fun Warning(onAccept: () -> Unit, onBack: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = Warn, modifier = Modifier.height(48.dp).width(48.dp))
        Text("Só em pista ou área fechada", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Text(
            "Arrancada e velocidade alta em via pública são infração e podem ser crime, além de arriscar você e quem está em volta. " +
                "Use este modo só em autódromo, kartódromo ou área fechada, com equipamento.",
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
        )
        Text(
            "O app só mede: a responsabilidade pelo lugar e pela pilotagem é sua.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Button(onClick = onAccept, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("Entendi, vou medir só em lugar fechado") }
        TextButton(onClick = onBack) { Text("Voltar") }
    }
}

@Composable
private fun Session(
    state: DragState,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onOpenAttempt: (Long) -> Unit,
    onEditMetrics: () -> Unit,
) {
    val rec = state.recording
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (state.dragActive) {
            item { Status(rec.drag, hasFix = rec.gps.level != GpsLevel.NONE) }
            rec.drag.lastRun?.let { run ->
                item { LastResult(run, rec.lastAttempt, state.metrics, onOpenAttempt) }
            }
        } else {
            item { Intro(state, onStart, onEditMetrics) }
        }
        if (state.summary.isNotEmpty()) {
            item { SectionTitle(if (state.dragActive) "Esta sessão" else "Sessão encerrada") }
            item { SummaryTable(state.summary) }
        }
        if (state.attempts.isNotEmpty()) {
            item { SectionTitle("Tentativas") }
            items(state.attempts, key = { it.attempt.id }) { row -> AttemptLine(row, state.metrics) { onOpenAttempt(row.attempt.id) } }
        }
        if (state.dragActive) {
            item {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HoldToStopButton(onStop = onStop)
                }
            }
        }
    }
}

@Composable
private fun Intro(state: DragState, onStart: () -> Unit, onEditMetrics: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        GiroCard {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(state.bike?.displayName ?: "Sem moto", style = MaterialTheme.typography.titleMedium)
                Text("Vai medir:", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.metrics.forEach { Pill(Format.metric(it), MaterialTheme.colorScheme.primary) }
                }
                Text(
                    if (state.rollout) "Rollout de 30 cm ligado" else "Rollout desligado",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = onEditMetrics, contentPadding = PaddingValues(0.dp)) { Text("Mudar medições") }
            }
        }
        Text(
            "Prenda o celular firme na moto, com o céu à vista. Pare a moto: quando aparecer PRONTO, pode acelerar. " +
                "A medição termina quando você para de novo.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(onClick = onStart, enabled = state.bike != null && !state.starting, modifier = Modifier.fillMaxWidth().height(64.dp)) {
            Icon(Icons.Outlined.Timer, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(if (state.sessionId != null && state.attempts.isNotEmpty()) "Nova sessão" else "Começar sessão", style = MaterialTheme.typography.titleMedium)
        }
        state.replayFile?.let { Pill("Simulando o GPS com $it", MaterialTheme.colorScheme.tertiary) }
    }
}

/** The big panel: Pare a moto → PRONTO → speed and timer (RF29). */
@Composable
private fun Status(live: DragLiveState, hasFix: Boolean) {
    GiroCard {
        Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            // Without a fresh fix the detector state is stale: never show PRONTO on old data
            if (!hasFix) {
                Text("Sem GPS", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
                Text("Espere o sinal voltar, com o céu à vista", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                return@Column
            }
            when (live.phase) {
                DragPhase.WAIT_STOP, DragPhase.FINISHED -> {
                    Text(
                        if (live.phase == DragPhase.FINISHED) "Medido!" else "Pare a moto",
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        "${Format.speed(live.speedKmh)} km/h · fique parado 2 s para armar",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                DragPhase.ARMED -> {
                    Text("PRONTO", style = MaterialTheme.typography.displayLarge, fontWeight = FontWeight.Black, color = Good)
                    Text("Pode acelerar quando quiser", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                DragPhase.RUNNING -> {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(Format.speed(live.speedKmh), fontSize = 96.sp, fontWeight = FontWeight.Black, lineHeight = 96.sp)
                        Text(" km/h", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(bottom = 16.dp))
                    }
                    Text(Format.seconds(live.elapsedS), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
                    if (live.partialResults.isNotEmpty()) {
                        FlowRow(
                            Modifier.padding(top = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            live.partialResults.forEach { r ->
                                Text("${Format.metric(r.metric)} ${Format.seconds(r.timeS)}", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** RF34: the times, the gap to the bike's best and the confidence badge. */
@Composable
private fun LastResult(run: DragRun, saved: SavedAttempt?, metrics: List<DragMetric>, onOpenAttempt: (Long) -> Unit) {
    GiroCard(Modifier.clickable(enabled = saved != null) { saved?.let { onOpenAttempt(it.attemptId) } }) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Última medição", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                if (saved?.newRecords?.isNotEmpty() == true) Pill("Novo recorde!", Good)
            }
            ordered(run.results, metrics).forEach { r -> ResultLine(r, saved) }
            Text(
                "Pico ${Format.speedWithUnit(run.peakSpeedKmh)} · ${Format.g(run.maxAccelG)} de aceleração",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ConfidenceBadge(run.confidence.confidence, run.confidence.issues)
            if (saved != null) Text("Toque para ver a curva", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun ResultLine(r: DragResult, saved: SavedAttempt?) {
    val key = r.metric.key
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(Format.metric(r.metric), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            val extra = listOfNotNull(
                r.endSpeedKmh?.let { "a ${Format.speedWithUnit(it)}" },
                r.distanceM?.let { "em ${Format.meters(it)}" },
            ).joinToString(" · ")
            if (extra.isNotEmpty()) Text(extra, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(Format.seconds(r.timeS), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            val previous = saved?.previousBests?.get(key)
            when {
                saved == null -> Unit
                key in saved.newRecords && previous != null -> Text("${Format.delta(r.timeS - previous)} · recorde", style = MaterialTheme.typography.labelMedium, color = Good)
                key in saved.newRecords -> Text("primeiro recorde", style = MaterialTheme.typography.labelMedium, color = Good)
                previous != null -> Text("${Format.delta(r.timeS - previous)} do seu melhor", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** RF35: best, mean and spread of the reliable attempts. */
@Composable
private fun SummaryTable(summary: List<MetricSummary>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row {
            Text("", Modifier.weight(1.3f))
            listOf("Melhor", "Média", "Variação").forEach {
                Text(it, Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End)
            }
        }
        summary.forEach { s ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1.3f)) {
                    Text(Format.metric(s.metric), style = MaterialTheme.typography.bodyMedium)
                    Text(Format.count(s.count, "confiável", "confiáveis"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(Format.seconds(s.bestS), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.End)
                Text(Format.seconds(s.meanS), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.End)
                Text("±" + Format.decimal(s.stdDevS, 2), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.End)
            }
        }
    }
}

@Composable
private fun AttemptLine(row: AttemptRow, metrics: List<DragMetric>, onClick: () -> Unit) {
    val headline = metrics.firstNotNullOfOrNull { m -> row.results[m.key]?.let { m to it } }
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("#${row.number}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.width(44.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    headline?.let { (m, r) -> "${Format.metric(m)} em ${Format.seconds(r.timeS)}" } ?: "Sem medição completa",
                    style = MaterialTheme.typography.bodyLarge,
                )
                Text(
                    "${Format.time(row.attempt.startedAt)} · pico ${Format.speedWithUnit(row.attempt.peakSpeedKmh)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(confidenceLabel(row.attempt.confidence), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        HorizontalDivider()
    }
}

/** Results in the order the rider configured. */
private fun ordered(results: List<DragResult>, metrics: List<DragMetric>): List<DragResult> =
    results.sortedBy { r -> metrics.indexOf(r.metric).let { if (it < 0) Int.MAX_VALUE else it } }
