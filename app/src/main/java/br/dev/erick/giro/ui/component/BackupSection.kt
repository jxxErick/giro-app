package br.dev.erick.giro.ui.component

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import br.dev.erick.giro.service.BackupService
import br.dev.erick.giro.viewmodel.BackupViewModel

/** Settings block to save and restore everything (RF47). */
@Composable
fun BackupSection() {
    val vm: BackupViewModel = viewModel(factory = BackupViewModel.Factory)
    val state by vm.state.collectAsStateWithLifecycle()
    var pending by rememberSaveable { mutableStateOf<String?>(null) }

    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(BackupService.MIME)) { uri ->
        uri?.let(vm::export)
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { pending = it.toString() }
    }

    HorizontalDivider(Modifier.padding(vertical = 8.dp))
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Backup", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        Text(
            "Salva motos, rolês, arrancadas, fotos e ajustes num arquivo .zip. Guarde no Drive ou no PC para trocar de celular sem perder nada.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = { save.launch(vm.suggestedName()) }, enabled = !state.busy, modifier = Modifier.weight(1f)) {
                Text("Fazer backup")
            }
            OutlinedButton(onClick = { open.launch(arrayOf(BackupService.MIME, "application/octet-stream")) }, enabled = !state.busy, modifier = Modifier.weight(1f)) {
                Text("Restaurar")
            }
        }
        if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        state.message?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
    }

    pending?.let { uri ->
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text("Restaurar este backup?") },
            text = { Text("Tudo o que está no app agora será trocado pelo conteúdo do backup. Depois o Giro reinicia.") },
            confirmButton = {
                TextButton(onClick = {
                    pending = null
                    vm.restore(uri.toUri())
                }) { Text("Restaurar") }
            },
            dismissButton = { TextButton(onClick = { pending = null }) { Text("Cancelar") } },
        )
    }

    if (state.restored) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Backup restaurado") },
            text = { Text("O Giro vai reiniciar para carregar seus dados.") },
            confirmButton = { TextButton(onClick = vm::restart) { Text("Reiniciar") } },
        )
    }
}
