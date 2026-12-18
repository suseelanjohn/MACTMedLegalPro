package com.kamarajlaw.mactmedlegal.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kamarajlaw.mactmedlegal.data.SceneItemEntity
import com.kamarajlaw.mactmedlegal.ui.theme.*
import kotlin.math.hypot

@Composable
fun AccidentSceneStudio(
    roadLayout: String,
    items: List<SceneItemEntity>,
    onChangeLayout: (String) -> Unit,
    onAddItem: (itemType: String, label: String, normX: Float, normY: Float, rotationDeg: Float) -> Unit,
    onMoveItem: (SceneItemEntity, Float, Float) -> Unit,
    onRotateItem: (SceneItemEntity, Float) -> Unit,
    onDeleteItem: (SceneItemEntity) -> Unit,
    onLoadPreset: (String) -> Unit,
    onClearAll: () -> Unit
) {
    var selectedItem by remember { mutableStateOf<SceneItemEntity?>(null) }
    var showGrid by remember { mutableStateOf(false) }
    var showMeasurements by remember { mutableStateOf(true) }
    var showSightlines by remember { mutableStateOf(false) }
    var weatherMode by remember { mutableStateOf("DAY") } // DAY, NIGHT, RAIN
    var compassAngle by remember { mutableIntStateOf(0) }

    val roadColor = when (weatherMode) {
        "NIGHT" -> Color(0xFF1E293B)
        "RAIN" -> Color(0xFF475569)
        else -> Color(0xFF334155)
    }
    val vergeColor = when (weatherMode) {
        "NIGHT" -> Color(0xFF0F172A)
        "RAIN" -> Color(0xFF94A3B8)
        else -> Color(0xFFDCFCE7)
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = CardWhite),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("Spot Mahazar Scene Studio v4", fontWeight = FontWeight.Bold, color = NavyPrimary)
                    Text("Drag • Rotate • Presets • Sightlines • Weather", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                }
                TextButton(onClick = onClearAll) { Text("Clear", color = CrimsonDanger) }
            }

            // 1-Tap Accident Scenario Presets
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(onClick = { onLoadPreset("HEAD_ON") }) { Text("Head-On") }
                OutlinedButton(onClick = { onLoadPreset("REAR_END") }) { Text("Rear-End") }
                OutlinedButton(onClick = { onLoadPreset("T_JUNCTION") }) { Text("T-Junction") }
                OutlinedButton(onClick = { onLoadPreset("PEDESTRIAN") }) { Text("Pedestrian Hit") }
            }

            // Road Layouts & Toggles
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("TWO_LANE" to "2-Lane", "FOUR_LANE" to "4-Lane", "T_JUNCTION" to "T-Jn", "CROSSROADS" to "4-Way")
                    .forEach { (layout, lbl) ->
                        FilterChip(selected = roadLayout == layout, onClick = { onChangeLayout(layout) }, label = { Text(lbl) })
                    }
                FilterChip(selected = showGrid, onClick = { showGrid = !showGrid }, label = { Text("Grid") })
                FilterChip(selected = showMeasurements, onClick = { showMeasurements = !showMeasurements }, label = { Text("Widths") })
                FilterChip(selected = showSightlines, onClick = { showSightlines = !showSightlines }, label = { Text("Sightlines") })
            }

            // Environment Mode (Day / Rain / Night) & Compass
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                listOf("DAY", "RAIN", "NIGHT").forEach { mode ->
                    FilterChip(selected = weatherMode == mode, onClick = { weatherMode = mode }, label = { Text(mode) })
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { compassAngle = (compassAngle + 90) % 360 }) {
                    Text("N↑ $compassAngle°")
                }
            }

            // Interactive Scene Reconstruction Canvas
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(vergeColor)
                    .border(1.dp, Color(0xFF94A3B8), RoundedCornerShape(18.dp))
                    .pointerInput(items) {
                        detectTapGestures { tap ->
                            val hit = items.minByOrNull { hypot(it.normX * size.width - tap.x, it.normY * size.height - tap.y) }
                            selectedItem = if (hit != null && hypot(hit.normX * size.width - tap.x, it.normY * size.height - tap.y) <= 56f) hit else null
                        }
                    }
                    .pointerInput(items) {
                        var dragged: SceneItemEntity? = null
                        detectDragGestures(
                            onDragStart = { start ->
                                dragged = items.minByOrNull { hypot(it.normX * size.width - start.x, it.normY * size.height - start.y) }
                                selectedItem = dragged
                            },
                            onDrag = { change, drag ->
                                change.consume()
                                dragged?.let { item ->
                                    val nx = ((item.normX * size.width + drag.x) / size.width).coerceIn(0.05f, 0.95f)
                                    val ny = ((item.normY * size.height + drag.y) / size.height).coerceIn(0.08f, 0.92f)
                                    onMoveItem(item, nx, ny)
                                    dragged = item.copy(normX = nx, normY = ny)
                                }
                            }
                        )
                    }
            ) {
                val w = size.width
                val h = size.height
                val dash = PathEffect.dashPathEffect(floatArrayOf(22f, 14f), 0f)

                // Road Shoulders & Main Highway
                drawRect(Color(0xFFD6D3D1).copy(alpha = 0.6f), Offset(0f, h * 0.24f), Size(w, h * 0.52f))
                drawRect(roadColor, Offset(0f, h * 0.28f), Size(w, h * 0.44f))
                drawLine(Color(0xFFFACC15), Offset(0f, h * 0.29f), Offset(w, h * 0.29f), 3f)
                drawLine(Color(0xFFFACC15), Offset(0f, h * 0.71f), Offset(w, h * 0.71f), 3f)

                if (roadLayout == "FOUR_LANE") {
                    drawRect(Color(0xFF16A34A), Offset(0f, h * 0.485f), Size(w, h * 0.03f))
                    drawLine(Color.White, Offset(0f, h * 0.39f), Offset(w, h * 0.39f), strokeWidth = 2.5f, pathEffect = dash)
                    drawLine(Color.White, Offset(0f, h * 0.61f), Offset(w, h * 0.61f), strokeWidth = 2.5f, pathEffect = dash)
                } else {
                    drawLine(Color.White, Offset(0f, h * 0.50f), Offset(w, h * 0.50f), strokeWidth = 3.5f, pathEffect = dash)
                }

                if (roadLayout == "CROSSROADS" || roadLayout == "T_JUNCTION") {
                    val topY = if (roadLayout == "T_JUNCTION") h * 0.50f else 0f
                    val roadH = if (roadLayout == "T_JUNCTION") h * 0.50f else h
                    drawRect(roadColor, Offset(w * 0.36f, topY), Size(w * 0.28f, roadH))
                    drawLine(Color.White, Offset(w * 0.50f, topY), Offset(w * 0.50f, topY + roadH), strokeWidth = 3f, pathEffect = dash)
                }

                // Scale Grid
                if (showGrid) {
                    val g = Color.White.copy(alpha = 0.14f)
                    for (i in 1..9) {
                        drawLine(g, Offset(w * i / 10f, 0f), Offset(w * i / 10f, h), 1f)
                        drawLine(g, Offset(0f, h * i / 10f), Offset(w, h * i / 10f), 1f)
                    }
                }

                // Rain Streaks Effect
                if (weatherMode == "RAIN") {
                    val rColor = Color(0xFFBAE6FD).copy(alpha = 0.35f)
                    for (i in 0..24) {
                        val rx = (i * 47f) % w
                        val ry = (i * 29f) % h
                        drawLine(rColor, Offset(rx, ry), Offset(rx - 10f, ry + 20f), 1.5f)
                    }
                }

                // Road Width Measurement Callouts
                if (showMeasurements) {
                    val mPaint = Paint().apply {
                        color = android.graphics.Color.parseColor("#0F2942")
                        textSize = 18f
                        typeface = Typeface.DEFAULT_BOLD
                        isAntiAlias = true
                    }
                    drawLine(Color(0xFF0F2942), Offset(18f, h * 0.28f), Offset(18f, h * 0.72f), 2.5f)
                    drawIntoCanvas { c ->
                        c.nativeCanvas.drawText("24 ft Tar Road", 24f, h * 0.26f, mPaint)
                    }
                }

                // Compass & Lane Labels
                val lblPaint = Paint().apply {
                    color = android.graphics.Color.WHITE
                    textSize = 20f
                    textAlign = Paint.Align.CENTER
                    typeface = Typeface.DEFAULT_BOLD
                    isAntiAlias = true
                }

                items.forEach { item ->
                    val pos = Offset(item.normX * w, item.normY * h)
                    val isSel = item.id == selectedItem?.id

                    // Driver Sightline Cones
                    if (showSightlines && (item.itemType == "LORRY" || item.itemType == "CAR" || item.itemType == "BIKE")) {
                        rotate(degrees = item.rotationDeg, pivot = pos) {
                            val cone = Path().apply {
                                moveTo(pos.x + 26f, pos.y)
                                lineTo(pos.x + 130f, pos.y - 42f)
                                lineTo(pos.x + 130f, pos.y + 42f)
                                close()
                            }
                            drawPath(cone, Color(0xFFFEF08A).copy(alpha = 0.18f))
                        }
                    }

                    rotate(degrees = item.rotationDeg, pivot = pos) {
                        when (item.itemType) {
                            "IMPACT_X" -> {
                                drawCircle(Color(0xFFEF4444).copy(alpha = 0.28f), 30f, pos)
                                drawCircle(Color(0xFFDC2626), 18f, pos)
                                drawLine(Color.White, Offset(pos.x - 8f, pos.y - 8f), Offset(pos.x + 8f, pos.y + 8f), strokeWidth = 3.5f)
                                drawLine(Color.White, Offset(pos.x + 8f, pos.y - 8f), Offset(pos.x - 8f, pos.y + 8f), strokeWidth = 3.5f)
                            }
                            "SKID" -> {
                                drawLine(Color(0xFF0F172A), Offset(pos.x - 42f, pos.y - 6f), Offset(pos.x + 42f, pos.y - 6f), strokeWidth = 4.5f, pathEffect = dash)
                                drawLine(Color(0xFF0F172A), Offset(pos.x - 42f, pos.y + 6f), Offset(pos.x + 42f, pos.y + 6f), strokeWidth = 4.5f, pathEffect = dash)
                            }
                            "ZEBRA" -> {
                                for (z in -2..2) drawRect(Color.White, Offset(pos.x - 16f, pos.y + z * 11f - 3f), Size(32f, 6f))
                            }
                            "LORRY" -> {
                                drawRoundRect(Color(0xFFF59E0B), Offset(pos.x - 44f, pos.y - 18f), Size(88f, 36f), CornerRadius(6f, 6f))
                                drawRect(Color(0xFFB45309), Offset(pos.x + 22f, pos.y - 16f), Size(20f, 32f))
                            }
                            "BIKE" -> {
                                drawRoundRect(Color(0xFF0284C7), Offset(pos.x - 24f, pos.y - 9f), Size(48f, 18f), CornerRadius(8f, 8f))
                            }
                            "PEDESTRIAN" -> {
                                drawCircle(Color(0xFFEC4899), 12f, pos)
                                drawCircle(Color.White, 12f, pos, style = Stroke(2f))
                            }
                            else -> {
                                drawRoundRect(Color(0xFF10B981), Offset(pos.x - 34f, pos.y - 15f), Size(68f, 30f), CornerRadius(8f, 8f))
                            }
                        }
                        if (isSel) drawCircle(Color.White, 28f, pos, style = Stroke(2.5f))
                    }
                    drawIntoCanvas { c -> c.nativeCanvas.drawText(item.label, pos.x, pos.y - 25f, lblPaint) }
                }
            }

            // Object Palette
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Button(onClick = { onAddItem("LORRY", "Lorry/Bus", 0.42f, 0.42f, 0f) }) { Text("+ Lorry") }
                Button(onClick = { onAddItem("CAR", "Car/Auto", 0.46f, 0.58f, 0f) }) { Text("+ Car") }
                Button(onClick = { onAddItem("BIKE", "Bike", 0.62f, 0.58f, 0f) }) { Text("+ Bike") }
                OutlinedButton(onClick = { onAddItem("PEDESTRIAN", "Pedestrian", 0.55f, 0.68f, 0f) }) { Text("+ Ped") }
                OutlinedButton(onClick = { onAddItem("IMPACT_X", "Impact X", 0.52f, 0.50f, 0f) }) { Text("+ Impact") }
                OutlinedButton(onClick = { onAddItem("SKID", "Skid Marks", 0.35f, 0.50f, 0f) }) { Text("+ Skid") }
                OutlinedButton(onClick = { onAddItem("ZEBRA", "Crosswalk", 0.50f, 0.50f, 0f) }) { Text("+ Zebra") }
            }

            // Selected Item Fine Controls
            selectedItem?.let { sel ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = {
                        val newRot = (sel.rotationDeg + 15f) % 360f
                        onRotateItem(sel, newRot)
                        selectedItem = sel.copy(rotationDeg = newRot)
                    }) { Text("Rotate +15°") }
                    OutlinedButton(onClick = {
                        val newRot = (sel.rotationDeg + 90f) % 360f
                        onRotateItem(sel, newRot)
                        selectedItem = sel.copy(rotationDeg = newRot)
                    }) { Text("+90°") }
                    TextButton(onClick = {
                        onDeleteItem(sel)
                        selectedItem = null
                    }) { Text("Delete ${sel.label}", color = CrimsonDanger) }
                }
            }
        }
    }
}
