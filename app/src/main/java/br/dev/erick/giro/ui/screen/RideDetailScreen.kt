package br.dev.erick.giro.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import br.dev.erick.giro.config.Format
import br.dev.erick.giro.dto.RideDetailState
import br.dev.erick.giro.engine.model.RideStats
import br.dev.erick.giro.engine.model.Split
import br.dev.erick.giro.engine.model.mpsToKmh
import br.dev.erick.giro.ui.chart.ChartColors
import br.dev.erick.giro.ui.chart.ProfileChart
import br.dev.erick.giro.ui.component.GiroTopBar
import br.dev.erick.giro.ui.component.Pill
import br.dev.erick.giro.ui.component.RouteMap
import br.dev.erick.giro.ui.component.RouteMarkers
import br.dev.erick.giro.ui.component.SectionTitle
import br.dev.erick.giro.ui.component.StatTile
import br.dev.erick.giro.viewmodel.RideDetailViewModel
import kotlin.math.roundToLong

@Composable
fun RideDetailScreen(onBack: () -> Unit, onShare: (Long) -> Unit) {
    val vm: RideDetailViewModel = viewModel(factory = RideDetailViewModel.Factory)
    val state by vm.state.collectAsStateWithLifecycle()
    var editing by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var cursor by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(state.deleted) { if (state.deleted) onBack() }

    if (editing) EditRideDialog(state, onDismiss = { editing = false }, onSave = { t, n, b -> vm.save(t, n, b); editing = false })
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Excluir este rolê?") },
            text = { Text("O trajeto e os números somem do celular. Não dá para desfazer.") },
            confirmButton = { TextButton(onClick = vm::delete) { Text("Excluir", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancelar") } },
        )
    }

    Scaffold(
        topBar = {
            GiroTopBar("Rolê", onBack = onBack, actions = {
                val ride = state.ride
                if (ride != null) {
                    IconButton(onClick = { onShare(ride.id) }) { Icon(Icons.Outlined.Share, contentDescription = "Compartilhar e exportar") }
                    IconButton(onClick = { editing = true }) { Icon(Icons.Outlined.Edit, contentDescription = "Editar") }
                    IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Outlined.Delete, contentDescription = "Excluir") }
                }
            })
        },
    ) { padding ->
        val ride = state.ride
        if (ride == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                if (!state.deleted) CircularProgressIndicator()
            }
            return@Scaffold
        }
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp, 0.dp, 16.dp, 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(ride.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(
                        listOfNotNull(Format.dateTime(ride.startedAt), state.bike?.displayName).joinToString(" · "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    ride.note?.let { Text(it, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 4.dp)) }
                    if (ride.recovered) {
                        Pill("Recuperado: o app foi fechado no meio", MaterialTheme.colorScheme.tertiary, Modifier.padding(top = 4.dp))
                    }
                }
            }
            item { MapBlock(state, cursor) }
            item { Numbers(ride.distanceM, ride.totalTimeMs, ride.movingTimeMs, state.stats) }
            item { Charts(state, cursor) { cursor = it } }
            val splits = state.stats?.splits.orEmpty()
            if (splits.isNotEmpty()) {
                item { SectionTitle("Parciais por km") }
                val fastest = splits.maxOf { it.avgSpeedMps }
                items(splits, key = { it.km }) { split -> SplitRow(split, fastest) }
            }
            state.stats?.let { stats ->
                item {
                    Text(
                        "GPS: ${Format.decimal(stats.sampleRateHz, 1)} pontos por segundo · " +
                            Format.count(stats.gapCount, "falha de sinal", "falhas de sinal"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun MapBlock(state: RideDetailState, cursor: Int?) {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val point = cursor?.let { state.profile?.positions?.getOrNull(it) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (state.loading) {
            Box(Modifier.fillMaxWidth().height(280.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else {
            RouteMap(
                route = state.route,
                markers = RouteMarkers(state.start, state.end, state.stats?.maxSpeedPoint),
                cursor = point,
                dark = dark,
                modifier = Modifier.fillMaxWidth().height(280.dp),
            )
        }
        // Marker key: shape and label carry the meaning, not color alone
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            val colors = ChartColors.current
            MarkerKey(Color.White, colors.surface, "Largada")
            MarkerKey(colors.surface, Color.White, "Chegada")
            MarkerKey(colors.series2, colors.surface, "Máxima")
        }
    }
}

@Composable
private fun MarkerKey(fill: Color, ring: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(12.dp).clip(CircleShape).background(fill).border(2.dp, ring, CircleShape))
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Numbers(distanceM: Double, totalMs: Long, movingMs: Long, stats: RideStats?) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Pair2({ StatTile("Distância", Format.km(distanceM), it, unit = "km") }, { StatTile("Em movimento", Format.clock(movingMs), it) })
        Pair2({ StatTile("Tempo total", Format.clock(totalMs), it) }, { StatTile("Máxima", stats?.let { s -> Format.speed(s.maxSpeedMps.mpsToKmh()) } ?: "–", it, unit = "km/h") })
        if (stats != null) {
            Pair2(
                { StatTile("Média em movimento", Format.speed(stats.avgMovingSpeedMps.mpsToKmh()), it, unit = "km/h") },
                { StatTile("Média total", Format.speed(stats.avgSpeedMps.mpsToKmh()), it, unit = "km/h") },
            )
            Pair2(
                { StatTile("Aceleração máx.", Format.decimal(stats.maxAccelG, 2), it, unit = "G") },
                { StatTile("Frenagem máx.", Format.decimal(stats.maxBrakeG, 2), it, unit = "G") },
            )
            if (stats.minAltitudeM != null && stats.maxAltitudeM != null) {
                Pair2(
                    { StatTile("Altitude", "${Format.decimal(stats.minAltitudeM!!, 0)}–${Format.decimal(stats.maxAltitudeM!!, 0)}", it, unit = "m") },
                    { StatTile("Subida acumulada", Format.decimal(stats.elevationGainM, 0), it, unit = "m") },
                )
            }
        }
    }
}

@Composable
private fun Pair2(first: @Composable (Modifier) -> Unit, second: @Composable (Modifier) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        first(Modifier.weight(1f))
        second(Modifier.weight(1f))
    }
}

@Composable
private fun Charts(state: RideDetailState, cursor: Int?, onCursor: (Int?) -> Unit) {
    val profile = state.profile ?: return
    if (profile.isEmpty) return
    val colors = ChartColors.current
    val km = { v: Double -> "${Format.decimal(v, 1)} km" }
    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        ProfileChart(
            xs = profile.distanceKm,
            ys = profile.speedKmh,
            color = colors.series1,
            title = "Velocidade (km/h)",
            formatY = { "${Format.speed(it)} km/h" },
            formatX = km,
            cursor = cursor,
            onCursor = onCursor,
        )
        profile.altitudeM?.let { altitude ->
            ProfileChart(
                xs = profile.distanceKm,
                ys = altitude,
                color = colors.series2,
                title = "Altitude (m)",
                formatY = { "${Format.decimal(it, 0)} m" },
                formatX = km,
                cursor = cursor,
                onCursor = onCursor,
                height = 120.dp,
                yFloorZero = false,
            )
        }
    }
}

@Composable
private fun SplitRow(split: Split, fastestMps: Double) {
    val colors = ChartColors.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("${split.km}", style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(32.dp))
        Text(
            Format.clock((split.timeS * 1000).roundToLong()),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.width(64.dp),
        )
        Box(Modifier.weight(1f).height(8.dp)) {
            val fraction = (split.avgSpeedMps / fastestMps).toFloat().coerceIn(0.02f, 1f)
            Box(Modifier.fillMaxWidth(fraction).height(8.dp).clip(RoundedCornerShape(4.dp)).background(colors.series1))
        }
        Text(
            "${Format.speed(split.avgSpeedMps.mpsToKmh())} km/h",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.width(80.dp).padding(start = 8.dp),
        )
    }
}

@Composable
private fun EditRideDialog(state: RideDetailState, onDismiss: () -> Unit, onSave: (String, String, Long) -> Unit) {
    val ride = state.ride ?: return
    var title by rememberSaveable { mutableStateOf(ride.title) }
    var note by rememberSaveable { mutableStateOf(ride.note.orEmpty()) }
    var bikeId by rememberSaveable { mutableLongStateOf(ride.bikeId) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Editar rolê") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(title, { title = it }, label = { Text("Título") }, singleLine = true)
                OutlinedTextField(note, { note = it }, label = { Text("Nota") }, minLines = 2)
                if (state.bikes.size > 1) {
                    Text("Moto", style = MaterialTheme.typography.labelLarge)
                    Column {
                        state.bikes.forEach { bike ->
                            FilterChip(selected = bike.id == bikeId, onClick = { bikeId = bike.id }, label = { Text(bike.displayName) })
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(title, note, bikeId) }) { Text("Salvar") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}
