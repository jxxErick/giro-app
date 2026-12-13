package br.dev.erick.giro.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import br.dev.erick.giro.config.Format
import br.dev.erick.giro.dto.RidePeriod
import br.dev.erick.giro.ui.component.EmptyState
import br.dev.erick.giro.ui.component.GiroTopBar
import br.dev.erick.giro.ui.component.RideRow
import br.dev.erick.giro.ui.component.StatTile
import br.dev.erick.giro.viewmodel.RidesViewModel

@Composable
fun RidesScreen(onOpenRide: (Long) -> Unit) {
    val vm: RidesViewModel = viewModel(factory = RidesViewModel.Factory)
    val state by vm.state.collectAsStateWithLifecycle()

    Scaffold(topBar = { GiroTopBar("Rolês") }) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(bottom = 24.dp)) {
            // One filter row above everything it scopes
            item {
                Column(Modifier.padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(RidePeriod.entries) { period ->
                            FilterChip(selected = state.period == period, onClick = { vm.selectPeriod(period) }, label = { Text(period.label) })
                        }
                    }
                    if (state.bikes.size > 1) {
                        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                FilterChip(selected = state.bikeId == null, onClick = { vm.selectBike(null) }, label = { Text("Todas as motos") })
                            }
                            items(state.bikes, key = { it.id }) { bike ->
                                FilterChip(selected = state.bikeId == bike.id, onClick = { vm.selectBike(bike.id) }, label = { Text(bike.displayName) })
                            }
                        }
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    StatTile(Format.count(state.items.size, "rolê", "rolês"), Format.km(state.totalDistanceM), Modifier.weight(1f), unit = "km")
                    StatTile("Em movimento", Format.duration(state.totalMovingMs), Modifier.weight(1f))
                    StatTile("Máxima", Format.speed(state.maxSpeedKmh), Modifier.weight(1f), unit = "km/h")
                }
                HorizontalDivider()
            }
            if (!state.loading && state.items.isEmpty()) {
                item { EmptyState("Nenhum rolê aqui", "Grave um rolê na tela de início ou mude o filtro.") }
            }
            items(state.items, key = { it.ride.id }) { item ->
                RideRow(item.ride, onClick = { onOpenRide(item.ride.id) }, bikeName = item.bikeName.takeIf { state.bikes.size > 1 })
                HorizontalDivider(Modifier.padding(horizontal = 16.dp))
            }
        }
    }
}
