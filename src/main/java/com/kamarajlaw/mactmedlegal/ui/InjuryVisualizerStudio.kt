package com.kamarajlaw.mactmedlegal.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kamarajlaw.mactmedlegal.data.InjuryPinEntity
import com.kamarajlaw.mactmedlegal.ui.theme.*
import kotlin.math.hypot

enum class AnatomicalLayer(val label: String) {
    ALL("All Layers"),
    SKELETAL("Skeletal / Bone"),
    NERVE("Nerve / Spine"),
    SOFT_TISSUE("Soft Tissue / Skin")
}

@Composable
fun InjuryVisualizerStudio(
    pins: List<InjuryPinEntity>,
    onAddPin: (normX: Float, normY: Float, regionName: String, isPosterior: Boolean) -> Unit,
    onSelectPin: (InjuryPinEntity) -> Unit,
    onDeletePin: (InjuryPinEntity) -> Unit
) {
    var isPosterior by remember { mutableStateOf(false) }
    var activeLayer by remember { mutableStateOf(AnatomicalLayer.ALL) }
    var showGrid by remember { mutableStateOf(true) }
    var showLabels by remember { mutableStateOf(true) }
    var showHeatmap by remember { mutableStateOf(false) }
    var showRuler by remember { mutableStateOf(false) }
    var filterSeverity by remember { mutableStateOf("ALL") }
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var selectedPinId by remember { mutableStateOf<Long?>(null) }

    val visiblePins = remember(pins, isPosterior, filterSeverity) {
        pins.filter {
            it.isPosterior == isPosterior &&
            (filterSeverity == "ALL" || it.severity.equals(filterSeverity, ignoreCase = true))
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = CardWhite),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Studio Header & View Switcher
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("MedLegal Injury Visualizer v4", fontWeight = FontWeight.Bold, color = NavyPrimary)
                    Text("Multi-layer 2D anatomy • Zoom • Disability Pins", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    FilterChip(selected = !isPosterior, onClick = { isPosterior = false }, label = { Text("Front") })
                    FilterChip(selected = isPosterior, onClick = { isPosterior = true }, label = { Text("Back") })
                }
            }

            // Layer & Severity Controls (Scrollable Toolbar)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AnatomicalLayer.entries.forEach { layer ->
                    FilterChip(
                        selected = activeLayer == layer,
                        onClick = { activeLayer = layer },
                        label = { Text(layer.label) }
                    )
                }
                FilterChip(selected = showHeatmap, onClick = { showHeatmap = !showHeatmap }, label = { Text("Heatmap") })
                FilterChip(selected = showGrid, onClick = { showGrid = !showGrid }, label = { Text("Grid") })
                FilterChip(selected = showLabels, onClick = { showLabels = !showLabels }, label = { Text("Labels") })
                FilterChip(selected = showRuler, onClick = { showRuler = !showRuler }, label = { Text("Ruler") })
            }

            // Severity Filter Bar
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Filter:", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                listOf("ALL", "GRIEVOUS", "NERVE", "SIMPLE").forEach { sev ->
                    FilterChip(selected = filterSeverity == sev, onClick = { filterSeverity = sev }, label = { Text(sev) })
                }
                Spacer(Modifier.weight(1f))
                if (scale != 1f || offset != Offset.Zero) {
                    TextButton(onClick = { scale = 1f; offset = Offset.Zero }) { Text("Reset Zoom") }
                }
            }

            // Interactive Zoomable & Pannable Anatomical Canvas
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(390.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFFF8FAFC))
                    .border(1.dp, Color(0xFFCBD5E1), RoundedCornerShape(18.dp))
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            scale = (scale * zoom).coerceIn(1f, 3.2f)
                            offset = if (scale > 1f) {
                                Offset(
                                    (offset.x + pan.x).coerceIn(-400f, 400f),
                                    (offset.y + pan.y).coerceIn(-400f, 400f)
                                )
                            } else Offset.Zero
                        }
                    }
                    .pointerInput(isPosterior, visiblePins, scale, offset) {
                        detectTapGestures { tap ->
                            val w = size.width.toFloat()
                            val h = size.height.toFloat()
                            val nx = (((tap.x - w / 2f - offset.x) / scale + w / 2f) / w).coerceIn(0.10f, 0.90f)
                            val ny = (((tap.y - h / 2f - offset.y) / scale + h / 2f) / h).coerceIn(0.05f, 0.95f)
                            val hit = visiblePins.minByOrNull { hypot((it.normX - nx) * w, (it.normY - ny) * h) }
                            if (hit != null && hypot((hit.normX - nx) * w, (hit.normY - ny) * h) <= 44f) {
                                selectedPinId = hit.id
                                onSelectPin(hit)
                            } else {
                                onAddPin(nx, ny, inferAnatomicalRegion(nx, ny, isPosterior), isPosterior)
                            }
                        }
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val cx = w / 2f

                    withTransform({
                        translate(offset.x, offset.y)
                        scale(scale, scale, pivot = Offset(cx, h / 2f))
                    }) {
                        // Clinical Background Grid & Ruler
                        if (showGrid) {
                            val gColor = Color(0xFFE2E8F0)
                            for (i in 1..11) {
                                drawLine(gColor, Offset(0f, h * i / 12f), Offset(w, h * i / 12f), 1f)
                                drawLine(gColor, Offset(w * i / 12f, 0f), Offset(w * i / 12f, h), 1f)
                            }
                            drawLine(Color(0xFF94A3B8), Offset(cx, h * 0.04f), Offset(cx, h * 0.96f), 1.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f))
                        }

                        if (showRuler) {
                            val rPaint = Paint().apply { color = android.graphics.Color.parseColor("#64748B"); textSize = 18f }
                            for (cm in 0..170 step 20) {
                                val ry = h * (0.06f + (1f - cm / 180f) * 0.88f)
                                drawLine(Color(0xFF64748B), Offset(8f, ry), Offset(22f, ry), 2f)
                                drawIntoCanvas { c -> c.nativeCanvas.drawText("${cm}cm", 26f, ry + 6f, rPaint) }
                            }
                        }

                        // Soft Tissue Silhouette Layer
                        val skinFill = if (activeLayer == AnatomicalLayer.SKELETAL) Color(0xFFF1F5F9) else Color(0xFFE2E8F0)
                        val skinStroke = Color(0xFF64748B)

                        drawCircle(skinFill, h * 0.062f, Offset(cx, h * 0.105f))
                        drawCircle(skinStroke, h * 0.062f, Offset(cx, h * 0.105f), style = Stroke(2.2f))
                        drawRect(skinFill, Offset(cx - w * 0.03f, h * 0.162f), Size(w * 0.06f, h * 0.04f))

                        val torso = Path().apply {
                            moveTo(cx - w * 0.135f, h * 0.205f); lineTo(cx + w * 0.135f, h * 0.205f)
                            lineTo(cx + w * 0.105f, h * 0.37f); lineTo(cx + w * 0.12f, h * 0.49f)
                            lineTo(cx - w * 0.12f, h * 0.49f); lineTo(cx - w * 0.105f, h * 0.37f); close()
                        }
                        drawPath(torso, skinFill); drawPath(torso, skinStroke, style = Stroke(2.2f))

                        val leftArm = Path().apply {
                            moveTo(cx - w * 0.135f, h * 0.21f); lineTo(cx - w * 0.22f, h * 0.36f); lineTo(cx - w * 0.25f, h * 0.51f)
                            lineTo(cx - w * 0.20f, h * 0.52f); lineTo(cx - w * 0.165f, h * 0.37f); lineTo(cx - w * 0.125f, h * 0.27f); close()
                        }
                        val rightArm = Path().apply {
                            moveTo(cx + w * 0.135f, h * 0.21f); lineTo(cx + w * 0.22f, h * 0.36f); lineTo(cx + w * 0.25f, h * 0.51f)
                            lineTo(cx + w * 0.20f, h * 0.52f); lineTo(cx + w * 0.165f, h * 0.37f); lineTo(cx + w * 0.125f, h * 0.27f); close()
                        }
                        drawPath(leftArm, skinFill); drawPath(leftArm, skinStroke, style = Stroke(2.2f))
                        drawPath(rightArm, skinFill); drawPath(rightArm, skinStroke, style = Stroke(2.2f))

                        val leftLeg = Path().apply {
                            moveTo(cx - w * 0.115f, h * 0.49f); lineTo(cx - w * 0.015f, h * 0.49f); lineTo(cx - w * 0.03f, h * 0.72f)
                            lineTo(cx - w * 0.04f, h * 0.93f); lineTo(cx - w * 0.10f, h * 0.93f); lineTo(cx - w * 0.095f, h * 0.72f); close()
                        }
                        val rightLeg = Path().apply {
                            moveTo(cx + w * 0.015f, h * 0.49f); lineTo(cx + w * 0.115f, h * 0.49f); lineTo(cx + w * 0.095f, h * 0.72f)
                            lineTo(cx + w * 0.10f, h * 0.93f); lineTo(cx + w * 0.04f, h * 0.93f); lineTo(cx + w * 0.03f, h * 0.72f); close()
                        }
                        drawPath(leftLeg, skinFill); drawPath(leftLeg, skinStroke, style = Stroke(2.2f))
                        drawPath(rightLeg, skinFill); drawPath(rightLeg, skinStroke, style = Stroke(2.2f))

                        // Skeletal Overlay Layer (Clavicles, Ribs/Spine, Femurs, Tibias, Humerus)
                        if (activeLayer == AnatomicalLayer.ALL || activeLayer == AnatomicalLayer.SKELETAL) {
                            val boneColor = Color(0xFFFFFFFF)
                            val boneEdge = Color(0xFF475569)
                            // Spine / Vertebrae
                            for (v in 0..12) {
                                val vy = h * (0.19f + v * 0.022f)
                                drawRoundRect(boneColor, Offset(cx - 7f, vy), Size(14f, 6f), CornerRadius(3f, 3f))
                                drawRoundRect(boneEdge, Offset(cx - 7f, vy), Size(14f, 6f), CornerRadius(3f, 3f), style = Stroke(1f))
                            }
                            if (!isPosterior) {
                                // Ribcage & Clavicles
                                drawLine(boneColor, Offset(cx - w * 0.12f, h * 0.21f), Offset(cx + w * 0.12f, h * 0.21f), strokeWidth = 5f)
                                for (r in 0..4) {
                                    val ry = h * (0.24f + r * 0.024f)
                                    drawLine(boneEdge, Offset(cx - w * 0.09f, ry), Offset(cx - 8f, ry + 5f), strokeWidth = 2.2f)
                                    drawLine(boneEdge, Offset(cx + w * 0.09f, ry), Offset(cx + 8f, ry + 5f), strokeWidth = 2.2f)
                                }
                            }
                            // Long Bones (Femurs & Tibias)
                            drawLine(boneColor, Offset(cx - w * 0.068f, h * 0.50f), Offset(cx - w * 0.065f, h * 0.71f), strokeWidth = 7f)
                            drawLine(boneColor, Offset(cx + w * 0.068f, h * 0.50f), Offset(cx + w * 0.065f, h * 0.71f), strokeWidth = 7f)
                            drawLine(boneColor, Offset(cx - w * 0.065f, h * 0.72f), Offset(cx - w * 0.068f, h * 0.91f), strokeWidth = 5.5f)
                            drawLine(boneColor, Offset(cx + w * 0.065f, h * 0.72f), Offset(cx + w * 0.068f, h * 0.91f), strokeWidth = 5.5f)
                        }

                        // Nerve / Spinal Tract Layer
                        if (activeLayer == AnatomicalLayer.NERVE) {
                            val nerveColor = Color(0xFF7C3AED)
                            drawLine(nerveColor, Offset(cx, h * 0.14f), Offset(cx, h * 0.48f), strokeWidth = 4f)
                            drawLine(nerveColor, Offset(cx, h * 0.22f), Offset(cx - w * 0.21f, h * 0.48f), strokeWidth = 2.5f)
                            drawLine(nerveColor, Offset(cx, h * 0.22f), Offset(cx + w * 0.21f, h * 0.48f), strokeWidth = 2.5f)
                            drawLine(nerveColor, Offset(cx, h * 0.48f), Offset(cx - w * 0.07f, h * 0.90f), strokeWidth = 2.5f)
                            drawLine(nerveColor, Offset(cx, h * 0.48f), Offset(cx + w * 0.07f, h * 0.90f), strokeWidth = 2.5f)
                        }

                        // Severity Heatmap Overlay
                        if (showHeatmap) {
                            visiblePins.forEach { pin ->
                                val pos = Offset(pin.normX * w, pin.normY * h)
                                val hColor = when (pin.severity) {
                                    "GRIEVOUS" -> Color(0x55DC2626)
                                    "NERVE" -> Color(0x557C3AED)
                                    else -> Color(0x55D97706)
                                }
                                drawCircle(hColor, radius = 42f + (pin.pinDisabilityPercent.toFloat() * 1.2f), center = pos)
                            }
                        }

                        // Render Numbered Trauma Pins & Labels
                        val numPaint = Paint().apply {
                            color = android.graphics.Color.WHITE
                            textSize = 24f
                            textAlign = Paint.Align.CENTER
                            typeface = Typeface.DEFAULT_BOLD
                            isAntiAlias = true
                        }
                        val lblPaint = Paint().apply {
                            color = android.graphics.Color.parseColor("#0F2942")
                            textSize = 18f
                            typeface = Typeface.DEFAULT_BOLD
                            isAntiAlias = true
                        }

                        visiblePins.forEachIndexed { idx, pin ->
                            val pinColor = when (pin.severity) {
                                "GRIEVOUS" -> Color(0xFFDC2626)
                                "NERVE" -> Color(0xFF7C3AED)
                                else -> Color(0xFFD97706)
                            }
                            val pos = Offset(pin.normX * w, pin.normY * h)
                            val isSel = pin.id == selectedPinId
                            drawCircle(pinColor.copy(alpha = 0.25f), if (isSel) 30f else 22f, pos)
                            if (isSel) drawCircle(pinColor, 24f, pos, style = Stroke(3f))
                            drawCircle(pinColor, 15f, pos)
                            drawIntoCanvas { c ->
                                c.nativeCanvas.drawText("${idx + 1}", pos.x, pos.y + 8f, numPaint)
                                if (showLabels) {
                                    val tag = "${pin.exhibitTag} ${if (pin.pinDisabilityPercent > 0) "${pin.pinDisabilityPercent.toInt()}%" else ""}"
                                    c.nativeCanvas.drawText(tag, pos.x + 20f, pos.y - 6f, lblPaint)
                                }
                            }
                        }
                    }
                }
            }

            // Quick Legend Row
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("● Red: Grievous/Fracture", style = MaterialTheme.typography.labelSmall, color = CrimsonDanger)
                Text("● Purple: Nerve/Spine", style = MaterialTheme.typography.labelSmall, color = PurpleNerve)
                Text("● Amber: Simple/Soft", style = MaterialTheme.typography.labelSmall, color = AmberWarn)
            }
        }
    }
}
