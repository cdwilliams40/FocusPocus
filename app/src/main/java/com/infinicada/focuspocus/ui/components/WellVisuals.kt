package com.infinicada.focuspocus.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.infinicada.focuspocus.R

// Shared visuals for the Mana Well and the pact: the same gauge, pause ring
// and minute chips appear on the Well tab, the pact overlay and the
// Request-time dialog, so the three read as one system.

/**
 * The Well's level as a large serif figure over a glowing bar: "18 min · of 30".
 * [fraction] is the level as a share of capacity (clamped to 0..1).
 */
@Composable
fun WellGauge(
    minutes: Int,
    capacityMinutes: Int,
    fraction: Float,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val description = stringResource(R.string.well_level_line, minutes, capacityMinutes)
    Column(modifier = modifier.clearAndSetSemantics { contentDescription = description }) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom
        ) {
            Text(
                text = minutes.toString(),
                style = MaterialTheme.typography.displayMedium,
                color = scheme.onSurface
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.well_gauge_minutes),
                style = MaterialTheme.typography.titleMedium,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = stringResource(R.string.well_gauge_capacity, capacityMinutes),
                style = MaterialTheme.typography.titleSmall,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        GlowBar(fraction = fraction)
    }
}

/** A rounded track with a gold-to-lavender fill, the Well's signature bar. */
@Composable
fun GlowBar(
    fraction: Float,
    modifier: Modifier = Modifier,
    height: Dp = 10.dp
) {
    val scheme = MaterialTheme.colorScheme
    val clamped = fraction.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(CircleShape)
            .background(scheme.surfaceContainerHighest)
    ) {
        if (clamped > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(clamped)
                    .clip(CircleShape)
                    .background(Brush.horizontalGradient(listOf(scheme.tertiary, scheme.primary)))
            )
        }
    }
}

/**
 * The anti-reflex pause as a draining ring with the seconds left in the
 * middle. Announced with the same words the old text line used. It stays
 * in place once the pause is over (showing a check), so the choices below
 * don't jump up under the thumb at the moment they become tappable.
 */
@Composable
fun PauseRing(
    remainingSeconds: Int,
    totalSeconds: Int,
    modifier: Modifier = Modifier,
    size: Dp = 64.dp
) {
    val scheme = MaterialTheme.colorScheme
    val track = scheme.surfaceContainerHighest
    val arc = scheme.primary
    val fraction = if (totalSeconds > 0) remainingSeconds.toFloat() / totalSeconds else 0f
    val done = remainingSeconds <= 0
    val description = stringResource(R.string.overlay_pact_wait, remainingSeconds)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clearAndSetSemantics { if (!done) contentDescription = description }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 5.dp.toPx()
            val inset = stroke / 2
            val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
            drawArc(
                color = track,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke)
            )
            drawArc(
                color = arc,
                startAngle = -90f,
                sweepAngle = 360f * fraction.coerceIn(0f, 1f),
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }
        if (done) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = null,
                tint = scheme.primary,
                modifier = Modifier.size(size / 2)
            )
        } else {
            Text(
                text = remainingSeconds.toString(),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = scheme.primary
            )
        }
    }
}

/**
 * The pact's minute choices as one row of round chips ("2 5 10 15 30" over
 * "minutes"), instead of a tall stack of buttons. Each chip is announced as
 * its full "5 minutes" label.
 */
@Composable
fun PactMinuteChips(
    choicesMinutes: List<Int>,
    enabled: Boolean,
    onChoose: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier = modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
        ) {
            choicesMinutes.forEach { minutes ->
                val label = pluralStringResource(R.plurals.overlay_pact_choice_minutes, minutes, minutes)
                OutlinedButton(
                    onClick = { onChoose(minutes) },
                    enabled = enabled,
                    shape = CircleShape,
                    border = BorderStroke(
                        1.dp,
                        if (enabled) scheme.primary.copy(alpha = 0.6f) else scheme.outlineVariant
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = scheme.primary),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                    // Flexible width: the overlay card can be under 260dp wide,
                    // and five fixed 48dp circles would not fit.
                    modifier = Modifier
                        .weight(1f)
                        .widthIn(max = 64.dp)
                        .heightIn(min = 48.dp)
                        .semantics { contentDescription = label }
                ) {
                    Text(
                        text = minutes.toString(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.pact_minutes_label),
            style = MaterialTheme.typography.labelMedium,
            color = scheme.onSurfaceVariant
        )
    }
}
