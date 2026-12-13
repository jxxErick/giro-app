package br.dev.erick.giro.ui.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import br.dev.erick.giro.config.Format
import br.dev.erick.giro.dto.GpsLevel
import br.dev.erick.giro.dto.GpsQuality
import br.dev.erick.giro.ui.theme.Bad
import br.dev.erick.giro.ui.theme.Good
import br.dev.erick.giro.ui.theme.Warn
import kotlinx.coroutines.launch

/** Stop button that needs a long press, so a glove or a bump does not end the ride (RF10). */
@Composable
fun HoldToStopButton(onStop: () -> Unit, modifier: Modifier = Modifier, size: Dp = 88.dp, holdMs: Int = 1200) {
    val progress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val stop by rememberUpdatedState(onStop)
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(size)
                .clip(CircleShape)
                .background(Bad)
                .semantics {
                    role = Role.Button
                    contentDescription = "Parar gravação"
                    onClick {
                        stop()
                        true
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures(onPress = {
                        val job = scope.launch {
                            progress.animateTo(1f, tween(holdMs, easing = LinearEasing))
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            stop()
                        }
                        tryAwaitRelease()
                        if (progress.value < 1f) {
                            job.cancel()
                            scope.launch { progress.animateTo(0f, tween(150)) }
                        }
                    })
                },
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(
                progress = { progress.value },
                modifier = Modifier.fillMaxSize().padding(4.dp),
                color = Color.White,
                trackColor = Color.Transparent,
                strokeWidth = 5.dp,
            )
            Icon(Icons.Filled.Stop, contentDescription = null, tint = Color.White, modifier = Modifier.size(size * 0.45f))
        }
        Text(
            "Segure para parar",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}

/** GPS signal: colored dot plus accuracy and satellites (RF12). */
@Composable
fun GpsBadge(gps: GpsQuality, modifier: Modifier = Modifier) {
    val (color, label) = when (gps.level) {
        GpsLevel.NONE -> MaterialTheme.colorScheme.onSurfaceVariant to "Procurando GPS…"
        GpsLevel.POOR -> Bad to "GPS fraco"
        GpsLevel.FAIR -> Warn to "GPS ok"
        GpsLevel.GOOD -> Good to "GPS bom"
    }
    val details = if (gps.level == GpsLevel.NONE) {
        ""
    } else {
        listOfNotNull(
            gps.satellites?.let { "$it sat" },
            gps.horizontalAccM?.let { "±${Format.decimal(it, 0)} m" },
        ).joinToString(" · ")
    }
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(color))
        Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        if (details.isNotEmpty()) {
            Text(details, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
