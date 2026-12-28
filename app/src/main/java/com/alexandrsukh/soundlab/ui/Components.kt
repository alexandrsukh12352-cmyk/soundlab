package com.alexandrsukh.soundlab.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alexandrsukh.soundlab.data.BAND_LABELS
import com.alexandrsukh.soundlab.data.BANDS_HZ
import com.alexandrsukh.soundlab.data.GAIN_MAX
import com.alexandrsukh.soundlab.data.GAIN_MIN
import com.alexandrsukh.soundlab.data.Preset
import java.util.Locale

fun formatDb(v: Float): String {
    val rounded = Math.round(v * 10f) / 10f
    val s = String.format(Locale.US, "%.1f", rounded)
    return if (rounded > 0f) "+$s" else s
}

fun formatMs(ms: Long): String {
    val totalSec = (ms / 1000).coerceAtLeast(0)
    val m = totalSec / 60
    val s = totalSec % 60
    return String.format(Locale.US, "%d:%02d", m, s)
}

/** Кривая эквалайзера (сглаженная линия + заливка). */
@Composable
fun EqCurve(
    gains: List<Float>,
    modifier: Modifier = Modifier,
    lineColor: Color = MaterialTheme.colorScheme.primary
) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val midY = h / 2f
        for (i in 1..3) {
            val y = h * i / 4f
            drawLine(Color.White.copy(alpha = 0.07f), Offset(0f, y), Offset(w, y), strokeWidth = 2f)
        }
        val values = if (gains.isEmpty()) List(BANDS_HZ.size) { 0f } else gains
        val pts = values.mapIndexed { i, g ->
            val x = if (values.size == 1) w / 2f else w * i / (values.size - 1).toFloat()
            val y = midY - (g.coerceIn(-12f, 12f) / 12f) * (midY * 0.8f)
            Offset(x, y)
        }
        if (pts.size < 2) return@Canvas

        val fill = Path()
        fill.moveTo(pts.first().x, h)
        fill.lineTo(pts.first().x, pts.first().y)
        for (i in 1 until pts.size) {
            val prev = pts[i - 1]
            val cur = pts[i]
            val cx = (prev.x + cur.x) / 2f
            fill.cubicTo(cx, prev.y, cx, cur.y, cur.x, cur.y)
        }
        fill.lineTo(pts.last().x, h)
        fill.close()
        drawPath(
            path = fill,
            brush = Brush.verticalGradient(
                colors = listOf(lineColor.copy(alpha = 0.35f), Color.Transparent),
                startY = 0f,
                endY = h
            )
        )

        val line = Path()
        line.moveTo(pts.first().x, pts.first().y)
        for (i in 1 until pts.size) {
            val prev = pts[i - 1]
            val cur = pts[i]
            val cx = (prev.x + cur.x) / 2f
            line.cubicTo(cx, prev.y, cx, cur.y, cur.x, cur.y)
        }
        drawPath(
            path = line,
            color = lineColor,
            style = Stroke(width = 4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        pts.forEach { drawCircle(lineColor, radius = 5f, center = it) }
    }
}

/** Вертикальный слайдер полосы (рисование + перетаскивание/тап). */
@Composable
fun VerticalBandSlider(
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    Canvas(
        modifier = modifier
            .pointerInput(range) {
                val r = 10.dp.toPx()
                fun valueAt(y: Float): Float {
                    val top = r
                    val bottom = (size.height - r).coerceAtLeast(top + 1f)
                    val frac = 1f - ((y - top) / (bottom - top)).coerceIn(0f, 1f)
                    return range.start + frac * (range.endInclusive - range.start)
                }
                detectTapGestures { onChange(valueAt(it.y)) }
            }
            .pointerInput(range) {
                val r = 10.dp.toPx()
                fun valueAt(y: Float): Float {
                    val top = r
                    val bottom = (size.height - r).coerceAtLeast(top + 1f)
                    val frac = 1f - ((y - top) / (bottom - top)).coerceIn(0f, 1f)
                    return range.start + frac * (range.endInclusive - range.start)
                }
                detectDragGestures { change, _ ->
                    change.consume()
                    onChange(valueAt(change.position.y))
                }
            }
    ) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val trackW = 6.dp.toPx()
        val thumbR = 10.dp.toPx()
        val top = thumbR
        val bottom = h - thumbR
        if (bottom <= top) return@Canvas
        val frac = ((value - range.start) / (range.endInclusive - range.start)).coerceIn(0f, 1f)
        val thumbY = bottom - frac * (bottom - top)

        drawRoundRect(
            color = trackColor,
            topLeft = Offset(cx - trackW / 2f, top),
            size = Size(trackW, bottom - top),
            cornerRadius = CornerRadius(trackW / 2f)
        )
        val midY = (top + bottom) / 2f
        val fromY = minOf(thumbY, midY)
        val toY = maxOf(thumbY, midY)
        if (toY - fromY > 1f) {
            drawRoundRect(
                color = activeColor.copy(alpha = 0.65f),
                topLeft = Offset(cx - trackW / 2f, fromY),
                size = Size(trackW, toY - fromY),
                cornerRadius = CornerRadius(trackW / 2f)
            )
        }
        drawCircle(color = activeColor, radius = thumbR, center = Offset(cx, thumbY))
        drawCircle(color = Color.White, radius = thumbR * 0.35f, center = Offset(cx, thumbY))
    }
}

/** Ряд вертикальных полос эквалайзера (все 10; можно чанк 5+5 с крупными подписями). */
@Composable
fun BandSliders(
    gains: List<Float>,
    onChange: (Int, Float) -> Unit,
    indices: IntRange = BANDS_HZ.indices,
    big: Boolean = false
) {
    val rowHeight = if (big) 200.dp else 180.dp
    val labelSize = if (big) 11.sp else 9.sp
    Column {
        Row(
            modifier = Modifier.fillMaxWidth().height(rowHeight),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            for (i in indices) {
                val g = gains.getOrElse(i) { 0f }
                Column(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = formatDb(g),
                        fontSize = labelSize,
                        maxLines = 1,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    VerticalBandSlider(
                        value = g,
                        range = GAIN_MIN..GAIN_MAX,
                        onChange = { onChange(i, it) },
                        modifier = Modifier.weight(1f).fillMaxWidth()
                            .padding(horizontal = if (big) 6.dp else 4.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(2.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            for (i in indices) {
                Text(
                    text = BAND_LABELS[i],
                    modifier = Modifier.weight(1f),
                    fontSize = labelSize,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PresetChips(presets: List<Preset>, selectedId: String, onSelect: (String) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        presets.forEach { p ->
            FilterChip(
                selected = p.id == selectedId,
                onClick = { onSelect(p.id) },
                label = { Text(p.name) }
            )
        }
    }
}

@Composable
fun ParamSlider(label: String, value: Float, onChange: (Float) -> Unit) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(
                "${(value * 100).toInt()}%",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(value = value, onValueChange = onChange, valueRange = 0f..1f)
    }
}

@Composable
fun SavePresetDialog(onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Сохранить пресет") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Название") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(onClick = { onSave(name); onDismiss() }) { Text("Сохранить") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        }
    )
}

@Composable
fun PresetPickerDialog(
    title: String,
    presets: List<Preset>,
    selectedId: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
                items(presets, key = { it.id }) { p ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onSelect(p.id)
                                onDismiss()
                            }
                            .padding(vertical = 10.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = p.id == selectedId, onClick = null)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                p.name,
                                fontWeight = if (p.id == selectedId) FontWeight.Bold else FontWeight.Normal
                            )
                            Text(
                                p.category,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    HorizontalDivider()
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Закрыть") }
        }
    )
}
