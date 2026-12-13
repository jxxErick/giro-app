package br.dev.erick.giro.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import br.dev.erick.giro.config.Format
import br.dev.erick.giro.ui.component.BikePhoto
import br.dev.erick.giro.ui.component.GiroTopBar
import br.dev.erick.giro.ui.component.RecordRow
import br.dev.erick.giro.ui.component.RideRow
import br.dev.erick.giro.ui.component.SectionTitle
import br.dev.erick.giro.ui.component.StatTile
import br.dev.erick.giro.viewmodel.BikeDetailViewModel

@Composable
fun BikeDetailScreen(onBack: () -> Unit, onEdit: (Long) -> Unit, onOpenRecord: (Long, String) -> Unit, onOpenRide: (Long) -> Unit) {
    val vm: BikeDetailViewModel = viewModel(factory = BikeDetailViewModel.Factory)
    val state by vm.state.collectAsStateWithLifecycle()
    var correcting by rememberSaveable { mutableStateOf(false) }
    val bike = state.bike

    if (correcting && bike != null) {
        OdometerDialog(state.odometerKm, onDismiss = { correcting = false }, onSave = { vm.correctOdometer(it); correcting = false })
    }

    Scaffold(
        topBar = {
            GiroTopBar(bike?.displayName ?: "Moto", onBack = onBack, actions = {
                if (bike != null) IconButton(onClick = { onEdit(bike.id) }) { Icon(Icons.Outlined.Edit, contentDescription = "Editar moto") }
            })
        },
    ) { padding ->
        if (bike == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { if (state.loading) CircularProgressIndicator() }
            return@Scaffold
        }
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(bottom = 32.dp)) {
            item {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    BikePhoto(bike.photoPath, 88.dp)
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Text("${bike.brand} ${bike.model}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        val details = listOfNotNull(
                            bike.year?.toString(),
                            bike.displacementCc?.let { "$it cc" },
                            bike.powerHp?.let { "${Format.decimal(it, 0)} cv" },
                        ).joinToString(" · ")
                        if (details.isNotEmpty()) Text(details, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            item {
                Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        StatTile("Odômetro estimado", Format.decimal(state.odometerKm, 0), Modifier.weight(1f), unit = "km")
                        StatTile("No app", Format.decimal(state.recordedKm, 0), Modifier.weight(1f), unit = "km")
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        StatTile("Rolês", state.rides.toString(), Modifier.weight(1f))
                        StatTile("Em movimento", Format.duration(state.movingMs), Modifier.weight(1f))
                    }
                    TextButton(onClick = { correcting = true }, contentPadding = PaddingValues(0.dp)) { Text("Corrigir odômetro") }
                }
            }
            item { SectionTitle("Recordes", Modifier.padding(start = 16.dp, top = 8.dp, bottom = 4.dp)) }
            items(state.records, key = { it.key }) { record ->
                RecordRow(record) { onOpenRecord(bike.id, record.key) }
                HorizontalDivider(Modifier.padding(horizontal = 16.dp))
            }
            if (state.recent.isNotEmpty()) {
                item { SectionTitle("Últimos rolês", Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp)) }
                items(state.recent, key = { it.id }) { ride ->
                    RideRow(ride, onClick = { onOpenRide(ride.id) })
                    HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                }
            }
        }
    }
}

/** RF04: type what the dashboard shows; the app keeps the difference as a correction. */
@Composable
private fun OdometerDialog(estimateKm: Double, onDismiss: () -> Unit, onSave: (Double) -> Unit) {
    var text by rememberSaveable { mutableStateOf(Format.plain(estimateKm)) }
    val value = Format.parseDecimal(text)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Corrigir odômetro") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Quanto marca o painel da moto agora?", style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(
                    text,
                    { text = it.filter { c -> c.isDigit() || c == ',' || c == '.' }.take(9) },
                    label = { Text("km") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = value == null || value < 0,
                )
            }
        },
        confirmButton = { TextButton(onClick = { value?.let(onSave) }, enabled = value != null && value >= 0) { Text("Salvar") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}
