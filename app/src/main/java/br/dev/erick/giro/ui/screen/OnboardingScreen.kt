package br.dev.erick.giro.ui.screen

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.TwoWheeler
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import br.dev.erick.giro.dto.OnboardingState
import br.dev.erick.giro.service.DeviceService
import br.dev.erick.giro.ui.component.GiroCard
import br.dev.erick.giro.ui.theme.Good
import br.dev.erick.giro.viewmodel.OnboardingViewModel

@Composable
fun OnboardingScreen(onFinished: (needsBike: Boolean) -> Unit) {
    val vm: OnboardingViewModel = viewModel(factory = OnboardingViewModel.Factory)
    val state by vm.state.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        vm.refresh()
        onPauseOrDispose { }
    }

    Column(
        Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(24.dp),
    ) {
        LinearProgressIndicator(
            progress = { (state.step + 1f) / OnboardingState.STEPS },
            modifier = Modifier.fillMaxWidth(),
        )
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(top = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (state.step) {
                0 -> Welcome()
                1 -> Permissions(state, vm::refresh)
                2 -> Battery(state, vm)
                else -> FirstBike(state)
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (state.step > 0) TextButton(onClick = vm::back) { Text("Voltar") }
            Spacer(Modifier.weight(1f))
            Button(
                onClick = { if (state.lastStep) vm.finish(onFinished) else vm.next() },
                modifier = Modifier.height(52.dp),
            ) {
                Text(
                    when {
                        !state.lastStep -> "Continuar"
                        state.hasBike -> "Começar"
                        else -> "Cadastrar moto"
                    },
                )
            }
        }
    }
}

@Composable
private fun Welcome() {
    Icon(Icons.Outlined.Speed, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(72.dp))
    Text("Bem-vindo ao Giro", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
    Bullet("Grava seus rolês com GPS: distância, médias, velocidade máxima, mapa e gráficos.")
    Bullet("Mede arrancadas: 0–60, 0–100, 201 m, 402 m e frenagem, com recorde por moto.")
    Bullet("Tudo fica só no seu celular. Sem conta e sem internet para gravar.")
    GiroCard {
        Text(
            "Pilote com atenção: não mexa no celular com a moto andando. Use um suporte e deixe a voz contar os números.",
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun Permissions(state: OnboardingState, refresh: () -> Unit) {
    val location = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { refresh() }
    val notifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refresh() }
    Text("Permissões", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
    PermissionItem(
        icon = Icons.Outlined.LocationOn,
        title = "Localização",
        text = "Precisa para gravar. Escolha \"Durante o uso do app\": o Giro mostra uma notificação enquanto grava e continua com a tela apagada.",
        granted = state.hasLocation,
        action = "Permitir localização",
    ) { location.launch(DeviceService.LOCATION_PERMISSIONS) }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        PermissionItem(
            icon = Icons.Outlined.Notifications,
            title = "Notificações",
            text = "Para mostrar o rolê na barra de notificações enquanto grava.",
            granted = state.hasNotifications,
            action = "Permitir notificações",
        ) { notifications.launch(Manifest.permission.POST_NOTIFICATIONS) }
    }
}

@Composable
private fun Battery(state: OnboardingState, vm: OnboardingViewModel) {
    val context = LocalContext.current
    Text("Bateria", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
    PermissionItem(
        icon = Icons.Outlined.BatteryChargingFull,
        title = "Sem economia de bateria",
        text = "Alguns celulares fecham apps em segundo plano para poupar bateria. Libere o Giro para o rolê não parar no meio.",
        granted = state.batteryOk,
        action = "Liberar o Giro",
    ) { runCatching { context.startActivity(vm.batteryIntent()) } }
    state.manufacturerTip?.let { tip ->
        GiroCard {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(tip, style = MaterialTheme.typography.bodyMedium)
                OutlinedButton(onClick = { runCatching { context.startActivity(vm.appSettingsIntent()) } }) {
                    Text("Abrir configurações do app")
                }
            }
        }
    }
}

@Composable
private fun FirstBike(state: OnboardingState) {
    Icon(Icons.Outlined.TwoWheeler, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(72.dp))
    if (state.hasBike) {
        Text("Tudo pronto", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("Sua moto já está na garagem. Bora gravar o primeiro rolê.", style = MaterialTheme.typography.bodyLarge)
    } else {
        Text("Cadastre sua moto", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(
            "Com a moto cadastrada, os rolês, o odômetro e os recordes ficam separados por moto. Dá para ter várias.",
            style = MaterialTheme.typography.bodyLarge,
        )
    }
    if (!state.hasLocation) {
        Text(
            "Sem a permissão de localização o Giro não consegue gravar. Dá para liberar depois.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
        )
    }
}

@Composable
private fun Bullet(text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun PermissionItem(
    icon: ImageVector,
    title: String,
    text: String,
    granted: Boolean,
    action: String,
    onRequest: () -> Unit,
) {
    GiroCard {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                if (granted) Icon(Icons.Outlined.CheckCircle, contentDescription = "Liberado", tint = Good)
            }
            Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (!granted) Button(onClick = onRequest) { Text(action) }
        }
    }
}
