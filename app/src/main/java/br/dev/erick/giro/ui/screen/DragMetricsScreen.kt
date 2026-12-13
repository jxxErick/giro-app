package br.dev.erick.giro.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import br.dev.erick.giro.config.Format
import br.dev.erick.giro.dto.DragMetricsState
import br.dev.erick.giro.dto.MetricKind
import br.dev.erick.giro.engine.model.DragMetric
import br.dev.erick.giro.ui.component.GiroTopBar
import br.dev.erick.giro.ui.component.SectionTitle
import br.dev.erick.giro.viewmodel.DragMetricsViewModel

@Composable
fun DragMetricsScreen(onBack: () -> Unit) {
    val vm: DragMetricsViewModel = viewModel(factory = DragMetricsViewModel.Factory)
    val state by vm.state.collectAsStateWithLifecycle()

    Scaffold(topBar = { GiroTopBar("Medições da arrancada", onBack = onBack) }) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(bottom = 32.dp)) {
            items(state.options, key = { it.metric.key }) { option ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(Format.metric(option.metric), style = MaterialTheme.typography.bodyLarge)
                        Text(describe(option.metric), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (option.custom) {
                        IconButton(onClick = { vm.remove(option.metric) }) { Icon(Icons.Outlined.Delete, contentDescription = "Remover ${Format.metric(option.metric)}") }
                    } else {
                        Switch(checked = option.enabled, onCheckedChange = { vm.toggle(option.metric, it) })
                    }
                }
                HorizontalDivider(Modifier.padding(horizontal = 16.dp))
            }
            item { AddForm(state, vm) }
        }
    }
}

@Composable
private fun AddForm(state: DragMetricsState, vm: DragMetricsViewModel) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionTitle("Adicionar medição")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricKind.entries.forEach { kind ->
                FilterChip(selected = state.kind == kind, onClick = { vm.setKind(kind) }, label = { Text(kind.label) })
            }
        }
        val number = KeyboardOptions(keyboardType = KeyboardType.Number)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            when (state.kind) {
                MetricKind.SPEED -> {
                    OutlinedTextField(state.from, vm::setFrom, label = { Text("De (km/h)") }, singleLine = true, keyboardOptions = number, modifier = Modifier.weight(1f))
                    OutlinedTextField(state.to, vm::setTo, label = { Text("Até (km/h)") }, singleLine = true, keyboardOptions = number, modifier = Modifier.weight(1f))
                }
                MetricKind.DISTANCE ->
                    OutlinedTextField(state.to, vm::setTo, label = { Text("Distância (m)") }, singleLine = true, keyboardOptions = number, modifier = Modifier.weight(1f))
                MetricKind.BRAKING ->
                    OutlinedTextField(state.from, vm::setFrom, label = { Text("Frear de (km/h) até parar") }, singleLine = true, keyboardOptions = number, modifier = Modifier.weight(1f))
            }
        }
        state.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
        Button(onClick = vm::add) { Text("Adicionar") }
    }
}

private fun describe(metric: DragMetric): String = when (metric) {
    is DragMetric.SpeedRange -> if (metric.fromKmh == 0) "Da largada até ${metric.toKmh} km/h" else "Retomada de ${metric.fromKmh} a ${metric.toKmh} km/h"
    is DragMetric.Distance -> "Da largada até ${metric.meters} m, com a velocidade na chegada"
    is DragMetric.Braking -> "Tempo e distância de ${metric.fromKmh} km/h até parar"
}
