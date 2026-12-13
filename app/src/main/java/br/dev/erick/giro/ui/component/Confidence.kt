package br.dev.erick.giro.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import br.dev.erick.giro.config.Format
import br.dev.erick.giro.engine.model.Confidence
import br.dev.erick.giro.engine.model.ConfidenceIssue
import br.dev.erick.giro.engine.model.ConfidenceReason
import br.dev.erick.giro.engine.model.mpsToKmh
import br.dev.erick.giro.ui.theme.Bad
import br.dev.erick.giro.ui.theme.Good
import br.dev.erick.giro.ui.theme.Warn

fun confidenceLabel(confidence: Confidence): String = when (confidence) {
    Confidence.RELIABLE -> "Confiável"
    Confidence.DOUBTFUL -> "Duvidosa"
    Confidence.INVALID -> "Inválida"
}

/** Why the badge is not green, in the rider's words (RF33). */
fun issueText(issue: ConfidenceIssue): String = when (issue.reason) {
    ConfidenceReason.SPEED_ACCURACY -> "velocidade imprecisa (±${Format.decimal(issue.value.mpsToKmh(), 1)} km/h)"
    ConfidenceReason.SATELLITES -> "poucos satélites (${issue.value.toInt()})"
    ConfidenceReason.SAMPLE_GAP -> "o GPS falhou por ${Format.decimal(issue.value, 1)} s"
    ConfidenceReason.SAMPLE_RATE -> "GPS lento (${Format.decimal(issue.value, 1)} pontos/s)"
    ConfidenceReason.HORIZONTAL_ACCURACY -> "posição imprecisa (±${Format.decimal(issue.value, 0)} m)"
    ConfidenceReason.DOWNHILL -> "descida de ${Format.decimal(issue.value, 1)}%"
    ConfidenceReason.SPEED_JUMP -> "salto de velocidade (${Format.decimal(issue.value, 1)} G)"
}

/** Status badge: a label and the reasons, never color alone. */
@Composable
fun ConfidenceBadge(confidence: Confidence, issues: List<ConfidenceIssue>, modifier: Modifier = Modifier) {
    val color = when (confidence) {
        Confidence.RELIABLE -> Good
        Confidence.DOUBTFUL -> Warn
        Confidence.INVALID -> Bad
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Pill(confidenceLabel(confidence), color)
        if (issues.isNotEmpty()) {
            Text(
                issues.joinToString(" · ", transform = ::issueText).replaceFirstChar { it.uppercase() },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (confidence != Confidence.RELIABLE) {
            Text("Não conta para recorde.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
