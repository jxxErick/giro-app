package br.dev.erick.giro.ui.screen

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import br.dev.erick.giro.ui.component.BikePhoto
import br.dev.erick.giro.ui.component.GiroTopBar
import br.dev.erick.giro.viewmodel.BikeEditViewModel

@Composable
fun BikeEditScreen(onDone: () -> Unit) {
    val vm: BikeEditViewModel = viewModel(factory = BikeEditViewModel.Factory)
    val state by vm.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.pickPhoto(uri)
    }

    LaunchedEffect(state.saved) { if (state.saved) onDone() }
    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            vm.messageShown()
        }
    }

    Scaffold(
        topBar = { GiroTopBar(if (state.isNew) "Nova moto" else "Editar moto", onBack = onDone) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val form = state.form
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                BikePhoto(form.photoPath, size = 96.dp)
                Column {
                    OutlinedButton(
                        onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        enabled = !state.importingPhoto,
                    ) {
                        if (state.importingPhoto) CircularProgressIndicator(Modifier.height(18.dp)) else Text("Escolher foto")
                    }
                    if (form.photoPath != null) TextButton(onClick = vm::removePhoto) { Text("Tirar foto") }
                }
            }

            Field("Marca *", form.brand, state.errors["brand"], capitalize = true) { v -> vm.edit { it.copy(brand = v) } }
            Field("Modelo *", form.model, state.errors["model"], capitalize = true) { v -> vm.edit { it.copy(model = v) } }
            Field("Apelido", form.nickname, null, capitalize = true) { v -> vm.edit { it.copy(nickname = v) } }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Field("Ano", form.year, state.errors["year"], Modifier.weight(1f), number = true) { v ->
                    vm.edit { it.copy(year = v.filter(Char::isDigit).take(4)) }
                }
                Field("Cilindrada (cc)", form.displacementCc, state.errors["displacementCc"], Modifier.weight(1f), number = true) { v ->
                    vm.edit { it.copy(displacementCc = v.filter(Char::isDigit).take(4)) }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Field("Potência (cv)", form.powerHp, state.errors["powerHp"], Modifier.weight(1f), decimal = true) { v ->
                    vm.edit { it.copy(powerHp = v) }
                }
                Field("Peso (kg)", form.weightKg, state.errors["weightKg"], Modifier.weight(1f), decimal = true) { v ->
                    vm.edit { it.copy(weightKg = v) }
                }
            }
            Field("Cor", form.color, null, capitalize = true) { v -> vm.edit { it.copy(color = v) } }
            Field(
                "Km no odômetro hoje",
                form.initialOdometerKm,
                state.errors["initialOdometerKm"],
                decimal = true,
                supporting = "O app soma os km que você gravar (dá para corrigir depois na ficha da moto).",
            ) { v -> vm.edit { it.copy(initialOdometerKm = v) } }

            if (!form.archived) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Moto padrão para gravar", Modifier.weight(1f))
                    Switch(checked = form.isDefault, onCheckedChange = { checked -> vm.edit { it.copy(isDefault = checked) } })
                }
            }

            Spacer(Modifier.height(8.dp))
            Button(onClick = vm::save, enabled = !state.saving, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Text("Salvar")
            }
            if (!state.isNew) {
                OutlinedButton(onClick = { vm.setArchived(!form.archived) }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (form.archived) "Tirar do arquivo" else "Arquivar moto")
                }
                Text(
                    "Arquivar esconde a moto da garagem sem apagar os rolês e recordes dela.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun Field(
    label: String,
    value: String,
    error: String?,
    modifier: Modifier = Modifier.fillMaxWidth(),
    number: Boolean = false,
    decimal: Boolean = false,
    capitalize: Boolean = false,
    supporting: String? = null,
    onChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        isError = error != null,
        supportingText = (error ?: supporting)?.let { text -> { Text(text) } },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            keyboardType = when {
                number -> KeyboardType.Number
                decimal -> KeyboardType.Decimal
                else -> KeyboardType.Text
            },
            capitalization = if (capitalize) KeyboardCapitalization.Words else KeyboardCapitalization.None,
        ),
        modifier = modifier,
    )
}
