package com.kurumi.hentai.ui.lock

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.min

private const val PIN_LENGTH = 4

/** Four-digit keypad. Calls [onComplete] as soon as the fourth digit lands. */
@Composable
fun PinPad(
    onComplete: (String) -> Unit,
    modifier: Modifier = Modifier,
    clearSignal: Int = 0,
    enabled: Boolean = true,
    error: Boolean = false,
) {
    var entry by remember { mutableStateOf("") }
    LaunchedEffect(clearSignal) { entry = "" }

    val dotColor = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    val emptyDotColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)

    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            repeat(PIN_LENGTH) { index ->
                val filled = index < entry.length
                Box(
                    modifier = Modifier
                        .size(13.dp)
                        .background(if (filled) dotColor else Color.Transparent, CircleShape)
                        .border(1.5.dp, if (filled) dotColor else emptyDotColor, CircleShape),
                )
            }
        }

        Spacer(Modifier.height(28.dp))

        val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "", "0", "back")
        keys.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                row.forEach { key ->
                    when (key) {
                        "" -> Spacer(Modifier.size(64.dp))
                        "back" -> KeyButton(
                            label = "⌫",
                            enabled = enabled && entry.isNotEmpty(),
                            onClick = { entry = entry.dropLast(1) },
                        )

                        else -> KeyButton(
                            label = key,
                            enabled = enabled,
                            onClick = {
                                if (entry.length >= PIN_LENGTH) return@KeyButton
                                val next = entry + key
                                entry = next
                                if (next.length == PIN_LENGTH) onComplete(next)
                            },
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

@Composable
private fun KeyButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.size(64.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.headlineSmall,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f),
            )
        }
    }
}

/**
 * 3x3 pattern grid. Connects every dot the finger passes over and submits once at least four
 * dots are used, the same rule Android's own pattern lock applies.
 */
@Composable
fun PatternPad(
    onComplete: (List<Int>) -> Unit,
    modifier: Modifier = Modifier,
    clearSignal: Int = 0,
    enabled: Boolean = true,
    error: Boolean = false,
) {
    var selected by remember { mutableStateOf<List<Int>>(emptyList()) }
    var cursor by remember { mutableStateOf<Offset?>(null) }
    LaunchedEffect(clearSignal) {
        selected = emptyList()
        cursor = null
    }

    val currentOnComplete by rememberUpdatedState(onComplete)
    val lineColor = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    val idleColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
    val idleFill = MaterialTheme.colorScheme.surfaceContainerHigh

    Canvas(
        modifier = modifier
            .aspectRatio(1f)
            .pointerInput(enabled, clearSignal) {
                if (!enabled) return@pointerInput
                detectDragGestures(
                    onDragStart = { position ->
                        selected = listOfNotNull(cellAt(position, size))
                        cursor = position
                    },
                    onDrag = { change, _ ->
                        cursor = change.position
                        val cell = cellAt(change.position, size)
                        if (cell != null && cell !in selected) selected = selected + cell
                    },
                    onDragEnd = {
                        cursor = null
                        val result = selected
                        selected = emptyList()
                        if (result.size >= PIN_LENGTH) currentOnComplete(result)
                    },
                    onDragCancel = {
                        cursor = null
                        selected = emptyList()
                    },
                )
            },
    ) {
        val step = size.minDimension / 3f
        val dotRadius = step * 0.11f
        val centers = List(9) { index ->
            Offset(step * (index % 3 + 0.5f), step * (index / 3 + 0.5f))
        }

        selected.zipWithNext().forEach { (from, to) ->
            drawLine(
                color = lineColor,
                start = centers[from],
                end = centers[to],
                strokeWidth = step * 0.05f,
                cap = StrokeCap.Round,
            )
        }
        cursor?.let { position ->
            selected.lastOrNull()?.let { last ->
                drawLine(
                    color = lineColor.copy(alpha = 0.55f),
                    start = centers[last],
                    end = position,
                    strokeWidth = step * 0.05f,
                    cap = StrokeCap.Round,
                )
            }
        }

        centers.forEachIndexed { index, center ->
            val active = index in selected
            drawCircle(
                color = if (active) lineColor else idleFill,
                radius = dotRadius * 2.1f,
                center = center,
            )
            drawCircle(
                color = if (active) lineColor else idleColor,
                radius = dotRadius * 2.1f,
                center = center,
                style = Stroke(width = min(step * 0.024f, 3f)),
            )
            if (active) {
                drawCircle(color = Color.White.copy(alpha = 0.9f), radius = dotRadius * 0.55f, center = center)
            }
        }
    }
}

/** Nearest dot to [position], or null when the finger is outside every dot's hit circle. */
private fun cellAt(position: Offset, size: IntSize): Int? {
    val step = min(size.width, size.height) / 3f
    if (step <= 0f) return null
    val column = (position.x / step).toInt()
    val row = (position.y / step).toInt()
    if (column !in 0..2 || row !in 0..2) return null
    val center = Offset(step * (column + 0.5f), step * (row + 0.5f))
    return if ((position - center).getDistance() <= step * 0.34f) row * 3 + column else null
}
