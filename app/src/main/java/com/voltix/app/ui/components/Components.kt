package com.voltix.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.voltix.app.util.fmt
import com.voltix.app.util.formatTime

@Composable
fun SectionCard(title: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}

@Composable
fun InfoRow(label: String, value: String, divider: Boolean = true) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Text(value, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
    }
    if (divider) HorizontalDivider()
}

@Composable
fun LevelRing(level: Int, charging: Boolean, modifier: Modifier = Modifier) {
    val color = when {
        level <= 15 && !charging -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.primary
    }
    val track = MaterialTheme.colorScheme.surfaceVariant
    Box(contentAlignment = Alignment.Center, modifier = modifier.size(200.dp)) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = Stroke(width = 16.dp.toPx(), cap = StrokeCap.Round)
            drawArc(track, 0f, 360f, false, style = stroke)
            drawArc(color, -90f, 360f * level / 100f, false, style = stroke)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("%$level", fontSize = 52.sp, fontWeight = FontWeight.Bold)
            if (charging) Text("⚡", fontSize = 20.sp)
        }
    }
}

/**
 * Simple time-series line chart. Breaks the line on gaps longer than 10 minutes.
 */
@Composable
fun LineChart(
    points: List<Pair<Long, Double>>,
    unit: String,
    color: Color,
    modifier: Modifier = Modifier,
    fixedMin: Double? = null,
    fixedMax: Double? = null,
    decimals: Int = 0,
) {
    if (points.size < 2) {
        Text(
            "Henüz yeterli veri yok. Uygulama veri topladıkça grafik dolacak.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier.padding(vertical = 24.dp),
        )
        return
    }
    val dataMin = points.minOf { it.second }
    val dataMax = points.maxOf { it.second }
    val minY = fixedMin ?: dataMin
    val maxY = (fixedMax ?: dataMax).let { if (it - minY < 1e-6) minY + 1 else it }
    val minX = points.first().first
    val maxX = points.last().first.coerceAtLeast(minX + 1)
    val grid = MaterialTheme.colorScheme.outlineVariant
    val spansDays = maxX - minX > 24 * 3_600_000L
    val timePattern = if (spansDays) "dd MMM HH:mm" else "HH:mm"

    Column(modifier) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("En düşük ${fmt(dataMin, decimals)}$unit", style = MaterialTheme.typography.labelMedium)
            Text("En yüksek ${fmt(dataMax, decimals)}$unit", style = MaterialTheme.typography.labelMedium)
        }
        Spacer(Modifier.height(6.dp))
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(150.dp)
        ) {
            val w = size.width
            val h = size.height
            for (i in 0..3) {
                val y = h * i / 3f
                drawLine(grid, Offset(0f, y), Offset(w, y), strokeWidth = 1f)
            }
            fun x(t: Long) = ((t - minX).toFloat() / (maxX - minX)) * w
            fun y(v: Double) = h - ((v - minY) / (maxY - minY)).toFloat().coerceIn(0f, 1f) * h

            val line = Path()
            val fill = Path()
            var segmentStart: Float? = null
            var prevX = 0f
            for ((i, p) in points.withIndex()) {
                val px = x(p.first)
                val py = y(p.second)
                val gap = i > 0 && p.first - points[i - 1].first > 10 * 60_000L
                if (i == 0 || gap) {
                    if (segmentStart != null) {
                        fill.lineTo(prevX, h); fill.lineTo(segmentStart, h); fill.close()
                    }
                    line.moveTo(px, py)
                    fill.moveTo(px, py)
                    segmentStart = px
                } else {
                    line.lineTo(px, py)
                    fill.lineTo(px, py)
                }
                prevX = px
            }
            segmentStart?.let { fill.lineTo(prevX, h); fill.lineTo(it, h); fill.close() }

            drawPath(fill, Brush.verticalGradient(listOf(color.copy(alpha = 0.35f), Color.Transparent)))
            drawPath(line, color, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round))
        }
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatTime(minX, timePattern), style = MaterialTheme.typography.labelSmall)
            Text(formatTime(maxX, timePattern), style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
fun StatTile(label: String, value: String, modifier: Modifier = Modifier, sub: String? = null) {
    Card(modifier) {
        Column(Modifier.padding(12.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            if (sub != null) Text(sub, style = MaterialTheme.typography.labelSmall)
        }
    }
}
