package br.dev.erick.giro.ui.screen

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import br.dev.erick.giro.config.Format
import br.dev.erick.giro.dto.CompareOption
import br.dev.erick.giro.dto.DragRunState
import br.dev.erick.giro.engine.model.Confidence
import br.dev.erick.giro.engine.model.DragMetric
import br.dev.erick.giro.engine.model.LaunchSource
import br.dev.erick.giro.ui.chart.ChartColors
import br.dev.erick.giro.ui.chart.CurveChart
import br.dev.erick.giro.ui.chart.CurveSeries
import br.dev.erick.giro.ui.component.ConfidenceBadge
import br.dev.erick.giro.ui.component.DragCardData
import br.dev.erick.giro.ui.component.GiroTopBar
import br.dev.erick.giro.ui.component.SectionTitle
import br.dev.erick.giro.ui.component.StatTile
import br.dev.erick.giro.ui.component.confidenceLabel
import br.dev.erick.giro.ui.component.renderDragCard
import br.dev.erick.giro.ui.theme.Bad
import br.dev.erick.giro.ui.theme.Good
import br.dev.erick.giro.ui.theme.Warn
import br.dev.erick.giro.viewmodel.DragRunViewModel
import kotlinx.coroutines.launch

@Composable
fun DragRunScreen(onBack: () -> Unit) {
    val vm: DragRunViewModel = viewModel(factory = DragRunViewModel.Factory)
    val state by vm.state.collectAsStateWithLifecycle()
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var sharing by remember { mutableStateOf(false) }
    val share: () -> Unit = {
        if (!sharing) {
            sharing = true
            scope.launch {
                runCatching {
                    val card = renderDragCard(context, cardData(state))
                    context.startActivity(vm.shareIntent(vm.image(card)))
                }.onFailure { Toast.makeText(context, "Não deu para gerar a imagem", Toast.LENGTH_LONG).show() }
                sharing = false
            }
        }
    }

    LaunchedEffect(state.deleted) { if (state.deleted) onBack() }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Excluir esta tentativa?") },
            text = { Text("Os tempos e a curva somem, e os recordes da moto são recalculados. Não dá para desfazer.") },
            confirmButton = { TextButton(onClick = vm::delete) { Text("Excluir", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancelar") } },
        )
    }

    Scaffold(
        topBar = {
            GiroTopBar("Tentativa", onBack = onBack, actions = {
                if (state.attempt != null) {
                    IconButton(onClick = share, enabled = !sharing && state.curve != null) { Icon(Icons.Outlined.Share, contentDescription = "Compartilhar") }
                    IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Outlined.Delete, contentDescription = "Excluir") }
                }
            })
        },
    ) { padding ->
        val attempt = state.attempt
        if (attempt == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { if (state.loading) CircularProgressIndicator() }
            return@Scaffold
        }
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp, 0.dp, 16.dp, 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(Format.dateTime(attempt.startedAt), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        listOf(
                            state.bikeName,
                            if (attempt.launchSource == LaunchSource.ACCELEROMETER) "largada pelo acelerômetro" else "largada pelo GPS",
                        ).filter { it.isNotBlank() }.joinToString(" · "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            item { ConfidenceBadge(attempt.confidence, attempt.issueList()) }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    state.results.sortedBy { order(it.metricKey) }.forEach { r ->
                        val metric = DragMetric.parse(r.metricKey) ?: return@forEach
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(Format.metric(metric), style = MaterialTheme.typography.bodyLarge)
                                val extra = listOfNotNull(
                                    r.endSpeedKmh?.let { "a ${Format.speedWithUnit(it)}" },
                                    r.distanceM?.let { "em ${Format.meters(it)}" },
                                ).joinToString(" · ")
                                if (extra.isNotEmpty()) Text(extra, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(Format.seconds(r.timeS), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    StatTile("Pico", Format.speed(attempt.peakSpeedKmh), Modifier.weight(1f), unit = "km/h")
                    StatTile("Aceleração máx.", Format.decimal(attempt.maxAccelG, 2), Modifier.weight(1f), unit = "G")
                    StatTile("Inclinação", attempt.slopePct?.let { Format.decimal(it, 1) } ?: "–", Modifier.weight(1f), unit = attempt.slopePct?.let { "%" })
                }
            }
            item { SectionTitle("Curva de velocidade") }
            item { Curve(state) }
            if (state.options.isNotEmpty()) {
                item { Compare(state, vm::compareWith) }
            }
        }
    }
}

@Composable
private fun Curve(state: DragRunState) {
    val colors = ChartColors.current
    val curve = state.curve ?: return
    val other = state.compareWith
    val series = buildList {
        add(CurveSeries("Esta", curve.timeS, curve.speedKmh, colors.series1))
        val compare = state.compareCurve
        if (other != null && compare != null) {
            add(CurveSeries(label(other, short = true), compare.timeS, compare.speedKmh, colors.series2))
        }
    }
    CurveChart(
        series = series,
        formatY = { "${Format.speed(it)} km/h" },
        formatX = { Format.seconds(it) },
    )
}

/** RF36: pick another attempt (any bike) to lay over this one. */
@Composable
private fun Compare(state: DragRunState, onPick: (CompareOption?) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Comparar com", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item { FilterChip(selected = state.compareWith == null, onClick = { onPick(null) }, label = { Text("Nenhuma") }) }
            items(state.options, key = { it.attempt.id }) { option ->
                FilterChip(
                    selected = state.compareWith?.attempt?.id == option.attempt.id,
                    onClick = { onPick(option) },
                    label = { Text(label(option, short = false)) },
                )
            }
        }
    }
}

private fun label(option: CompareOption, short: Boolean): String {
    val date = Format.dayMonth(option.attempt.startedAt) + " " + Format.time(option.attempt.startedAt)
    return if (short) date else "$date · ${option.bikeName} · ${Format.speed(option.attempt.peakSpeedKmh)} km/h"
}

/** RF45: the attempt as a story card, the first configured metric as the headline. */
private fun cardData(state: DragRunState): DragCardData {
    val attempt = requireNotNull(state.attempt)
    val results = state.results.sortedBy { order(it.metricKey) }.mapNotNull { r -> DragMetric.parse(r.metricKey)?.let { it to r } }
    val head = results.firstOrNull()
    return DragCardData(
        bikeName = state.bikeName,
        photoPath = state.bikePhoto,
        date = Format.dateTime(attempt.startedAt),
        headlineLabel = head?.let { Format.metric(it.first) } ?: "Pico",
        headlineValue = head?.let { Format.seconds(it.second.timeS) } ?: Format.speedWithUnit(attempt.peakSpeedKmh),
        others = results.drop(1).map { (m, r) -> Format.metric(m) to Format.seconds(r.timeS) },
        curveTimeS = state.curve?.timeS ?: DoubleArray(0),
        curveSpeedKmh = state.curve?.speedKmh ?: DoubleArray(0),
        badge = "Medição " + confidenceLabel(attempt.confidence).lowercase(),
        badgeColor = when (attempt.confidence) {
            Confidence.RELIABLE -> Good
            Confidence.DOUBTFUL -> Warn
            Confidence.INVALID -> Bad
        }.toArgb(),
    )
}

private fun order(key: String): Int = DragMetric.DEFAULTS.indexOfFirst { it.key == key }.let { if (it < 0) Int.MAX_VALUE else it }
