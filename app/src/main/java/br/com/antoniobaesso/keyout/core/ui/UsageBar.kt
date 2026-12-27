package br.com.antoniobaesso.keyout.core.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import br.com.antoniobaesso.keyout.R
import br.com.antoniobaesso.keyout.core.ui.UsageBar
import br.com.antoniobaesso.keyout.core.ui.barFraction
import br.com.antoniobaesso.keyout.core.ui.formatDuration

/** Barra horizontal de [value] em relação a [total]. O valor precisa estar escrito ao lado: a barra é só visual. */
@Composable
fun UsageBar(value: Long, total: Long, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary) {
    Box(modifier.fillMaxWidth().height(6.dp).background(MaterialTheme.colorScheme.surfaceVariant, CircleShape)) {
        Box(Modifier.fillMaxWidth(barFraction(value, total)).fillMaxHeight().background(color, CircleShape))
    }
}

/** Tamanho em relação a [total], crescendo a partir de zero. Um valor pequeno continua visível. */
@Composable
fun barFraction(value: Long, total: Long): Float {
    val target = if (value <= 0 || total <= 0) 0f else (value.toFloat() / total).coerceIn(0.02f, 1f)
    var shown by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(target) { shown = target }
    val fraction by animateFloatAsState(shown, label = "barra")
    return fraction
}

@Composable
fun formatDuration(ms: Long): String {
    val minutes = (ms / 60_000).toInt()
    return when {
        minutes == 0 -> stringResource(R.string.duration_less)
        minutes < 60 -> stringResource(R.string.minutes_short, minutes)
        else -> stringResource(R.string.duration_hours, minutes / 60, minutes % 60)
    }
}
