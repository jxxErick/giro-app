package br.dev.erick.giro.ui.screen

import android.content.ActivityNotFoundException
import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import br.dev.erick.giro.config.Format
import br.dev.erick.giro.ui.component.GiroTopBar
import br.dev.erick.giro.ui.component.RideCardData
import br.dev.erick.giro.ui.component.renderRideCard
import br.dev.erick.giro.viewmodel.RideShareViewModel
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun RideShareScreen(onBack: () -> Unit) {
    val vm: RideShareViewModel = viewModel(factory = RideShareViewModel.Factory)
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var card by remember { mutableStateOf<Bitmap?>(null) }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(state.ride, state.route) {
        val ride = state.ride ?: return@LaunchedEffect
        card = renderRideCard(
            context,
            RideCardData(
                title = ride.title,
                date = Format.dateTime(ride.startedAt),
                bikeName = state.bike?.displayName.orEmpty(),
                photoPath = state.bike?.photoPath,
                stats = listOf(
                    Triple("Distância", Format.km(ride.distanceM), "km"),
                    Triple("Em movimento", Format.clock(ride.movingTimeMs), ""),
                    Triple("Média", Format.speed(ride.avgMovingSpeedKmh), "km/h"),
                    Triple("Máxima", Format.speed(ride.maxSpeedKmh), "km/h"),
                ),
                route = state.route,
            ),
        )
    }

    fun share(make: suspend () -> File?, mime: String, title: String) {
        if (busy) return
        busy = true
        scope.launch {
            val file = runCatching { make() }.getOrNull()
            busy = false
            if (file == null) {
                Toast.makeText(context, "Não deu para gerar o arquivo", Toast.LENGTH_LONG).show()
                return@launch
            }
            try {
                context.startActivity(vm.shareIntent(file, mime, title))
            } catch (_: ActivityNotFoundException) {
                Toast.makeText(context, "Nenhum app para receber o arquivo", Toast.LENGTH_LONG).show()
            }
        }
    }

    Scaffold(topBar = { GiroTopBar("Compartilhar", onBack = onBack) }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.fillMaxWidth(0.72f).aspectRatio(9f / 16f).clip(RoundedCornerShape(16.dp)), contentAlignment = Alignment.Center) {
                val image = card
                if (image != null) {
                    Image(image.asImageBitmap(), contentDescription = "Card do rolê para compartilhar")
                } else {
                    CircularProgressIndicator()
                }
            }
            Button(
                onClick = { card?.let { c -> share({ vm.image(c) }, "image/png", "Compartilhar card") } },
                enabled = card != null && !busy,
                modifier = Modifier.fillMaxWidth().height(56.dp),
            ) {
                Icon(Icons.Outlined.Share, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Compartilhar imagem")
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = { share(vm::gpx, "application/gpx+xml", "Exportar GPX") }, enabled = !state.loading && !busy, modifier = Modifier.weight(1f)) {
                    Text("Exportar GPX")
                }
                OutlinedButton(onClick = { share(vm::csv, "text/csv", "Exportar CSV") }, enabled = !state.loading && !busy, modifier = Modifier.weight(1f)) {
                    Text("Exportar CSV")
                }
            }
            Text(
                "O GPX abre no Strava, no Google Earth e em outros apps de mapa. O CSV traz cada ponto do GPS como foi gravado.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
