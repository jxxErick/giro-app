package br.dev.erick.giro.ui.screen

import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import br.dev.erick.giro.config.Format
import br.dev.erick.giro.dto.HomeState
import br.dev.erick.giro.dto.RecordingMode
import br.dev.erick.giro.service.DeviceService
import br.dev.erick.giro.service.RecordingForegroundService
import br.dev.erick.giro.ui.component.BikePhoto
import br.dev.erick.giro.ui.component.EmptyState
import br.dev.erick.giro.ui.component.GiroCard
import br.dev.erick.giro.ui.component.GiroTopBar
import br.dev.erick.giro.ui.component.Pill
import br.dev.erick.giro.ui.component.RideRow
import br.dev.erick.giro.ui.component.SectionTitle
import br.dev.erick.giro.ui.theme.Bad
import br.dev.erick.giro.viewmodel.HomeViewModel

@Composable
fun HomeScreen(
    onOpenLive: () -> Unit,
    onOpenDrag: () -> Unit,
    onOpenRide: (Long) -> Unit,
    onOpenRides: () -> Unit,
    onAddBike: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val vm: HomeViewModel = viewModel(factory = HomeViewModel.Factory)
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }

    val start = {
        vm.startRide {
            RecordingForegroundService.start(context)
            onOpenLive()
        }
    }
    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result[Manifest.permission.ACCESS_FINE_LOCATION] == true) {
            start()
        } else {
            Toast.makeText(context, "Sem a localização precisa não dá para gravar. Libere nas configurações do app.", Toast.LENGTH_LONG).show()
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

    state.openRide?.let { ride ->
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Um rolê ficou aberto") },
            text = {
                Text("O app foi fechado durante \"${ride.title}\". Quer continuar gravando ou finalizar com o que já foi gravado?")
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.continueOpenRide {
                        RecordingForegroundService.start(context)
                        onOpenLive()
                    }
                }) { Text("Continuar") }
            },
            dismissButton = {
                TextButton(onClick = { vm.finishOpenRide { id -> if (id != null) onOpenRide(id) } }) { Text("Finalizar") }
            },
        )
    }

    Scaffold(
        topBar = {
            GiroTopBar("Giro", actions = {
                IconButton(onClick = onOpenSettings) { Icon(Icons.Outlined.Settings, contentDescription = "Ajustes") }
            })
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        if (!state.loading && state.bike == null) {
            EmptyState(
                title = "Cadastre sua moto",
                text = "Os rolês e recordes ficam guardados por moto.",
                modifier = Modifier.padding(padding),
            ) { Button(onClick = onAddBike) { Text("Cadastrar moto") } }
            return@Scaffold
        }
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(vertical = 8.dp),
        ) {
            item { BikeHeader(state, vm::selectBike) }
            item {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    val rec = state.recording
                    if (rec.active) {
                        GiroCard(Modifier.clickable { if (rec.mode == RecordingMode.RIDE) onOpenLive() else onOpenDrag() }) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Icon(Icons.Filled.FiberManualRecord, contentDescription = null, tint = Bad)
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        if (rec.mode == RecordingMode.RIDE) "Gravando rolê" else "Modo arrancada ligado",
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                    Text(
                                        if (rec.mode == RecordingMode.RIDE) {
                                            "${Format.kmWithUnit(rec.stats.distanceM)} · ${Format.clock(rec.elapsedMs)}"
                                        } else {
                                            Format.count(rec.attempts, "tentativa", "tentativas")
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text("Abrir", color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    } else {
                        Button(
                            onClick = requestAndStart,
                            enabled = !state.starting,
                            modifier = Modifier.fillMaxWidth().height(64.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        ) {
                            Icon(Icons.Filled.FiberManualRecord, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Gravar rolê", style = MaterialTheme.typography.titleMedium)
                        }
                        OutlinedButton(onClick = onOpenDrag, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                            Icon(Icons.Outlined.Timer, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Modo arrancada")
                        }
                    }
                    state.replayFile?.let {
                        Pill("Simulando o GPS com $it", MaterialTheme.colorScheme.tertiary)
                    }
                }
            }
            if (state.recent.isNotEmpty()) {
                item {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        SectionTitle("Últimos rolês", Modifier.weight(1f))
                        TextButton(onClick = onOpenRides) { Text("Ver todos") }
                    }
                }
                items(state.recent, key = { it.id }) { ride ->
                    RideRow(ride, onClick = { onOpenRide(ride.id) })
                    HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                }
            }
        }
    }
}

@Composable
private fun BikeHeader(state: HomeState, onSelect: (Long) -> Unit) {
    val bike = state.bike ?: return
    var open by remember { mutableStateOf(false) }
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = state.bikes.size > 1) { open = true }
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BikePhoto(bike.photoPath, size = 56.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(bike.displayName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Text(
                "${Format.decimal(state.bikeKm, 0)} km no odômetro · ${Format.count(state.bikeRides, "rolê", "rolês")}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (state.bikes.size > 1) {
            Icon(Icons.Outlined.ExpandMore, contentDescription = "Trocar de moto", modifier = Modifier.size(28.dp))
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                state.bikes.forEach { other ->
                    DropdownMenuItem(
                        text = { Text(other.displayName) },
                        onClick = {
                            open = false
                            onSelect(other.id)
                        },
                    )
                }
            }
        }
    }
}
