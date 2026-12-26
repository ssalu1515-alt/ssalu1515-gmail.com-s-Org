package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.EqBandState
import com.example.ui.localization.ForceLtr
import kotlin.math.abs
import kotlin.math.roundToInt

private val SidePadding = 26.dp
private val TopPadding = 16.dp
private val TouchRadius = 32.dp

/** The equalizer curve: drag a dot up or down to change that frequency. */
@Composable
fun EqGraphEditor(
  bands: List<EqBandState>,
  enabled: Boolean,
  onLevelChange: (index: Int, levelMb: Int) -> Unit,
  onChangeFinished: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val currentBands by rememberUpdatedState(bands)
  val currentOnChange by rememberUpdatedState(onLevelChange)
  val currentOnFinished by rememberUpdatedState(onChangeFinished)
  val lineColor = if (enabled) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outline
  val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
  val description = stringResource(R.string.eq_graph_description)

  // Low frequencies are on the left in every language.
  ForceLtr {
    Column(modifier) {
      Canvas(
        Modifier
          .fillMaxWidth()
          .height(260.dp)
          .testTag("eq_graph")
          .semantics { contentDescription = description }
          .pointerInput(enabled) {
            if (!enabled) return@pointerInput
            val top = TopPadding.toPx()
            val usable = size.height - top * 2
            awaitEachGesture {
              val down = awaitFirstDown()
              val start = currentBands
              val points = bandPoints(start, size.width.toFloat(), size.height.toFloat(), SidePadding.toPx(), top)
              val index = points.indices.minByOrNull { abs(points[it].x - down.position.x) }
                ?: return@awaitEachGesture
              // Touches away from a dot are left alone, so the page still scrolls over the graph.
              if ((points[index] - down.position).getDistance() > TouchRadius.toPx()) return@awaitEachGesture
              down.consume()
              val band = start[index]
              val span = band.maxLevelMb - band.minLevelMb
              var moved = false
              while (true) {
                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed) break
                val dy = change.position.y - down.position.y
                val level = (band.levelMb - dy / usable * span).roundToInt()
                  .coerceIn(band.minLevelMb, band.maxLevelMb)
                if (moved || level != band.levelMb) {
                  moved = true
                  currentOnChange(index, level)
                }
                change.consume()
              }
              if (moved) currentOnFinished()
            }
          },
      ) {
        val top = TopPadding.toPx()
        val points = bandPoints(bands, size.width, size.height, SidePadding.toPx(), top)
        if (points.isEmpty()) return@Canvas
        val bottom = size.height - top
        points.forEach { drawLine(gridColor, Offset(it.x, top), Offset(it.x, bottom), 1.dp.toPx()) }
        listOf(top, size.height / 2f, bottom).forEach { y ->
          drawLine(gridColor, Offset(points.first().x, y), Offset(points.last().x, y), 1.dp.toPx())
        }
        val line = Path().apply {
          moveTo(points.first().x, points.first().y)
          points.drop(1).forEach { lineTo(it.x, it.y) }
        }
        val fill = Path().apply {
          addPath(line)
          lineTo(points.last().x, bottom)
          lineTo(points.first().x, bottom)
          close()
        }
        drawPath(fill, Brush.verticalGradient(listOf(lineColor.copy(alpha = 0.6f), Color.Transparent), top, bottom))
        drawPath(line, lineColor, style = Stroke(5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        points.forEach {
          drawCircle(lineColor, 10.dp.toPx(), it)
          drawCircle(Color.White, 8.5.dp.toPx(), it)
        }
      }
      FrequencyLabels(bands)
    }
  }
}

/** Frequency names, each centred under its dot. */
@Composable
private fun FrequencyLabels(bands: List<EqBandState>) {
  Layout(
    content = {
      bands.forEach {
        Text(
          text = formatFrequencyLabel(it.centerFreqHz),
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
          maxLines = 1,
          softWrap = false,
        )
      }
    },
    modifier = Modifier.fillMaxWidth(),
  ) { measurables, constraints ->
    val placeables = measurables.map { it.measure(Constraints()) }
    val side = SidePadding.toPx()
    val step = (constraints.maxWidth - side * 2) / (placeables.size - 1).coerceAtLeast(1)
    layout(constraints.maxWidth, placeables.maxOfOrNull { it.height } ?: 0) {
      placeables.forEachIndexed { i, p ->
        val x = (side + step * i - p.width / 2f).roundToInt()
        p.place(x.coerceIn(0, (constraints.maxWidth - p.width).coerceAtLeast(0)), 0)
      }
    }
  }
}

private fun bandPoints(
  bands: List<EqBandState>,
  width: Float,
  height: Float,
  side: Float,
  top: Float,
): List<Offset> {
  val step = (width - side * 2) / (bands.size - 1).coerceAtLeast(1)
  return bands.mapIndexed { i, band ->
    val span = (band.maxLevelMb - band.minLevelMb).coerceAtLeast(1).toFloat()
    val level = ((band.levelMb - band.minLevelMb) / span).coerceIn(0f, 1f)
    Offset(side + step * i, top + (1f - level) * (height - top * 2))
  }
}

fun formatFrequencyLabel(hz: Int): String {
  // The marks keep "60 Hz" left-to-right inside Arabic text.
  val text = when {
    hz < 1000 -> "$hz Hz"
    hz % 1000 == 0 -> "${hz / 1000} kHz"
    else -> String.format(java.util.Locale.US, "%.1f kHz", hz / 1000f)
  }
  return "\u2066$text\u2069"
}
