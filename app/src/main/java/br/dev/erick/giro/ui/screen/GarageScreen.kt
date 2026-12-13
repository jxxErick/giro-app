package br.dev.erick.giro.ui.screen

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import br.dev.erick.giro.dto.GarageRow
import br.dev.erick.giro.ui.component.BikePhoto
import br.dev.erick.giro.ui.component.EmptyState
import br.dev.erick.giro.config.Format
import br.dev.erick.giro.ui.component.GiroCard
import br.dev.erick.giro.ui.component.GiroTopBar
import br.dev.erick.giro.ui.component.Pill
import br.dev.erick.giro.viewmodel.GarageViewModel

@Composable
fun GarageScreen(onOpenBike: (Long) -> Unit, onAddBike: () -> Unit) {
    val vm: GarageViewModel = viewModel(factory = GarageViewModel.Factory)
    val state by vm.state.collectAsStateWithLifecycle()

    Scaffold(
        topBar = { GiroTopBar("Garagem") },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAddBike,
                icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                text = { Text("Adicionar moto") },
            )
        },
    ) { padding ->
        if (!state.loading && state.rows.isEmpty() && !state.hasArchived) {
            EmptyState(
                title = "Sua garagem está vazia",
                text = "Cadastre a sua moto para gravar rolês e guardar os recordes dela.",
                modifier = Modifier.padding(padding),
            )
            return@Scaffold
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(state.rows, key = { it.bike.id }) { row ->
                BikeCard(row, onClick = { onOpenBike(row.bike.id) }, onMakeDefault = { vm.makeDefault(row.bike.id) })
            }
            if (state.hasArchived) {
                item {
                    Row(
                        Modifier.fillMaxWidth().padding(top = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Mostrar motos arquivadas", Modifier.weight(1f))
                        Switch(checked = state.showArchived, onCheckedChange = { vm.toggleArchived() })
                    }
                }
            }
        }
    }
}

@Composable
private fun BikeCard(row: GarageRow, onClick: () -> Unit, onMakeDefault: () -> Unit) {
    val bike = row.bike
    GiroCard(Modifier.clickable(onClick = onClick)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BikePhoto(bike.photoPath, size = 64.dp)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(bike.displayName, style = MaterialTheme.typography.titleMedium)
                val details = listOfNotNull(
                    if (bike.nickname.isNullOrBlank()) null else "${bike.brand} ${bike.model}",
                    bike.year?.toString(),
                    bike.displacementCc?.let { "$it cc" },
                ).joinToString(" · ")
                if (details.isNotEmpty()) {
                    Text(details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(
                    "${Format.decimal(row.odometerKm, 0)} km no odômetro · ${Format.count(row.rides, "rolê", "rolês")}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            when {
                bike.archived -> Pill("Arquivada", MaterialTheme.colorScheme.onSurfaceVariant)
                bike.isDefault -> Pill("Padrão", MaterialTheme.colorScheme.primary)
                else -> TextButton(onClick = onMakeDefault) { Text("Usar") }
            }
        }
    }
}
