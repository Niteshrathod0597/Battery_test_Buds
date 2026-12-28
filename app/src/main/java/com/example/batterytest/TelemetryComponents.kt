package com.example.batterytest

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Formats station key like "station_1" -> "Station 1". */
fun stationTitle(s: String): String = when (s) {
    "station_1" -> "Station 1"
    "station_2" -> "Station 2"
    else -> s.replace('_', ' ').replaceFirstChar { it.uppercase() }
}

/** Formats duration ms as MM:SS. */
fun formatClock(ms: Long): String {
    val safe = ms.coerceAtLeast(0L)
    return "%02d:%02d".format(safe / 60_000L, (safe / 1000L) % 60L)
}

/** Formats a relative "last seen" age when offline. */
fun formatAge(nowMs: Long, tsMs: Long?): String {
    if (tsMs == null || tsMs <= 0L || nowMs <= tsMs) return "No data"
    val sec = (nowMs - tsMs) / 1000L
    return when {
        sec < 60 -> "${sec}s ago"
        sec < 3600 -> "${sec / 60}m ago"
        sec < 86400 -> "${sec / 3600}h ago"
        else -> "${sec / 86400}d ago"
    }
}

@Composable
fun StatusBadge(online: Boolean, modifier: Modifier = Modifier) {
    val bg = if (online) AppColors.OnlineBg else AppColors.OfflineBg
    val border = if (online) AppColors.OnlineBorder else AppColors.OfflineBorder
    val fg = if (online) AppColors.OnlineText else AppColors.OfflineText
    val label = if (online) "Online" else "Offline"

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(fg)
        )
        Text(
            text = label,
            color = fg,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
fun MiniTag(text: String, color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.14f))
            .border(1.dp, color.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
            .padding(horizontal = 7.dp, vertical = 2.dp)
    ) {
        Text(
            text = text,
            color = color,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

/**
 * Translucent 3D glass cylinder gauge inspired by the Water Level reference UI.
 * Displays an empty frosted cylinder with a warm glowing amber base ring when level is null/0,
 * or fills smoothly with glowing cyan/emerald/amber liquid when a percentage is available.
 */
@Composable
fun GlassCylinderGauge(
    percent: Int?,
    modifier: Modifier = Modifier,
    accentOverride: Color? = null
) {
    val targetFraction = (percent?.coerceIn(0, 100)?.div(100f)) ?: 0f
    val level by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = tween(durationMillis = 550),
        label = "cylinderLevel"
    )

    val fillColor = accentOverride ?: when {
        percent == null || percent <= 20 -> AppColors.AccentAmberGlow
        percent <= 45 -> Color(0xFF38BDF8)
        else -> AppColors.AccentCyan
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val rx = w * 0.44f
        val ry = (w * 0.095f).coerceAtLeast(6.dp.toPx()).coerceAtMost(h * 0.10f)
        val cx = w / 2f
        val topY = ry + 4.dp.toPx()
        val bottomY = h - ry - 4.dp.toPx()
        val bodyHeight = (bottomY - topY).coerceAtLeast(1f)
        val leftX = cx - rx
        val rightX = cx + rx

        // Soft ambient glow beneath cylinder base
        val baseGlowColor = if (level > 0.02f) fillColor else AppColors.AccentAmberGlow
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(
                    baseGlowColor.copy(alpha = if (level > 0.02f) 0.50f else 0.72f),
                    baseGlowColor.copy(alpha = 0.22f),
                    Color.Transparent
                ),
                center = Offset(cx, bottomY),
                radius = rx * 1.15f
            ),
            topLeft = Offset(cx - rx * 1.05f, bottomY - ry * 1.25f),
            size = Size(rx * 2.10f, ry * 2.50f)
        )

        // Glowing amber/colored bottom ellipse plate (echoing the reference image base ring)
        drawOval(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    baseGlowColor.copy(alpha = if (level > 0.02f) 0.40f else 0.45f),
                    if (level > 0.02f) fillColor.copy(alpha = 0.95f) else Color(0xFFFFC145),
                    if (level > 0.02f) fillColor.copy(alpha = 0.85f) else Color(0xFFF5930A),
                    baseGlowColor.copy(alpha = if (level > 0.02f) 0.40f else 0.45f)
                ),
                startX = leftX,
                endX = rightX
            ),
            topLeft = Offset(cx - rx * 0.93f, bottomY - ry * 0.78f),
            size = Size(rx * 1.86f, ry * 1.56f)
        )

        // Outer subtle cyan-slate ring around base
        drawOval(
            color = Color(0xFF475C7A).copy(alpha = 0.55f),
            topLeft = Offset(cx - rx * 1.02f, bottomY - ry * 0.95f),
            size = Size(rx * 2.04f, ry * 1.90f),
            style = Stroke(width = 1.dp.toPx())
        )

        // Cylinder body clipping path
        val bodyPath = Path().apply {
            moveTo(leftX, topY)
            lineTo(leftX, bottomY)
            arcTo(
                rect = androidx.compose.ui.geometry.Rect(leftX, bottomY - ry, rightX, bottomY + ry),
                startAngleDegrees = 180f,
                sweepAngleDegrees = -180f,
                forceMoveTo = false
            )
            lineTo(rightX, topY)
            arcTo(
                rect = androidx.compose.ui.geometry.Rect(leftX, topY - ry, rightX, topY + ry),
                startAngleDegrees = 0f,
                sweepAngleDegrees = -180f,
                forceMoveTo = false
            )
            close()
        }

        // Frosted glass body background
        drawPath(
            path = bodyPath,
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color(0xFF1A2434).copy(alpha = 0.85f),
                    Color(0xFF283447).copy(alpha = 0.52f),
                    Color(0xFF121A26).copy(alpha = 0.68f),
                    Color(0xFF0A1019).copy(alpha = 0.88f)
                ),
                startX = leftX,
                endX = rightX
            )
        )

        // Liquid fill when percentage > 0
        if (level > 0.01f) {
            val surfaceY = bottomY - bodyHeight * level.coerceIn(0f, 1f)
            clipPath(bodyPath) {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            fillColor.copy(alpha = 0.85f),
                            fillColor.copy(alpha = 0.55f),
                            fillColor.copy(alpha = 0.35f)
                        ),
                        startY = surfaceY,
                        endY = bottomY + ry
                    ),
                    topLeft = Offset(leftX, surfaceY),
                    size = Size(rx * 2f, (bottomY - surfaceY) + ry * 1.2f)
                )
            }
            // Liquid meniscus ellipse
            drawOval(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        fillColor.copy(alpha = 0.60f),
                        Color.White.copy(alpha = 0.48f),
                        fillColor.copy(alpha = 0.65f)
                    ),
                    startX = leftX,
                    endX = rightX
                ),
                topLeft = Offset(leftX, surfaceY - ry * 0.85f),
                size = Size(rx * 2f, ry * 1.70f)
            )
        }

        // Left specular glass highlight streak
        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.0f),
                    Color.White.copy(alpha = 0.14f),
                    Color.White.copy(alpha = 0.0f)
                ),
                startX = leftX + rx * 0.12f,
                endX = leftX + rx * 0.38f
            ),
            topLeft = Offset(leftX + rx * 0.12f, topY + ry * 0.4f),
            size = Size(rx * 0.26f, bodyHeight - ry * 0.6f)
        )

        // Subtle side wall outlines
        drawLine(
            color = Color.White.copy(alpha = 0.42f),
            start = Offset(leftX, topY),
            end = Offset(leftX, bottomY),
            strokeWidth = 1.dp.toPx()
        )
        drawLine(
            color = Color.White.copy(alpha = 0.22f),
            start = Offset(rightX, topY),
            end = Offset(rightX, bottomY),
            strokeWidth = 1.dp.toPx()
        )

        // Crisp top glass rim ellipse
        drawOval(
            color = Color.White.copy(alpha = 0.06f),
            topLeft = Offset(leftX, topY - ry),
            size = Size(rx * 2f, ry * 2f)
        )
        drawOval(
            color = Color.White.copy(alpha = 0.46f),
            topLeft = Offset(leftX, topY - ry),
            size = Size(rx * 2f, ry * 2f),
            style = Stroke(width = 1.dp.toPx())
        )
    }
}

/** Compact vertical L/R RMS level bars inside the dashboard hero chamber. */
@Composable
fun VerticalAudioMeters(
    leftRms: Float?,
    rightRms: Float?,
    threshold: Float,
    topScale: Float,
    modifier: Modifier = Modifier
) {
    val safeTop = topScale.coerceAtLeast(30f)
    val lFrac by animateFloatAsState(
        targetValue = ((leftRms ?: 0f) / safeTop).coerceIn(0f, 1f),
        animationSpec = tween(220),
        label = "lMeter"
    )
    val rFrac by animateFloatAsState(
        targetValue = ((rightRms ?: 0f) / safeTop).coerceIn(0f, 1f),
        animationSpec = tween(220),
        label = "rMeter"
    )
    val thrFrac = (threshold / safeTop).coerceIn(0f, 1f)

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        MeterColumn("L", lFrac, thrFrac, AppColors.AccentLeft)
        MeterColumn("R", rFrac, thrFrac, AppColors.AccentRight)
    }
}

@Composable
private fun MeterColumn(
    label: String,
    fraction: Float,
    thrFraction: Float,
    color: Color
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Canvas(
            modifier = Modifier
                .width(12.dp)
                .height(92.dp)
                .clip(RoundedCornerShape(6.dp))
        ) {
            // Track background
            drawRoundRect(
                color = Color(0xFF141D2D),
                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
            )
            // Filled level
            if (fraction > 0.01f) {
                val fillH = size.height * fraction
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(color, color.copy(alpha = 0.45f)),
                        startY = size.height - fillH,
                        endY = size.height
                    ),
                    topLeft = Offset(0f, size.height - fillH),
                    size = Size(size.width, fillH),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                )
            }
            // Threshold marker line
            val ty = (size.height * (1f - thrFraction)).coerceIn(2f, size.height - 2f)
            drawLine(
                color = AppColors.OfflineText.copy(alpha = 0.9f),
                start = Offset(0f, ty),
                end = Offset(size.width, ty),
                strokeWidth = 1.5.dp.toPx()
            )
        }
        Text(
            text = label,
            color = color,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

/** Sleek horizontal progress track with a glowing dot at the active end (matching reference). */
@Composable
fun TelemetryProgressBar(
    progress: Float,
    color: Color = AppColors.AccentCyan,
    modifier: Modifier = Modifier
) {
    val clamped by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(400),
        label = "progressBar"
    )
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(10.dp)
    ) {
        val trackH = 4.dp.toPx()
        val cy = size.height / 2f
        val top = cy - trackH / 2f
        drawRoundRect(
            color = AppColors.TrackBg,
            topLeft = Offset(0f, top),
            size = Size(size.width, trackH),
            cornerRadius = CornerRadius(trackH, trackH)
        )
        val fillW = (size.width * clamped).coerceAtLeast(0f)
        if (fillW > 0f) {
            drawRoundRect(
                color = color,
                topLeft = Offset(0f, top),
                size = Size(fillW, trackH),
                cornerRadius = CornerRadius(trackH, trackH)
            )
        }
        val dotX = if (clamped > 0.01f) fillW.coerceIn(4.dp.toPx(), size.width - 4.dp.toPx())
        else size.width - 3.dp.toPx()
        drawCircle(
            color = if (clamped > 0.01f) color else Color(0xFF6B7B94),
            radius = 3.dp.toPx(),
            center = Offset(dotX, cy)
        )
    }
}

/**
 * Full-width dark oscilloscope waveform chart.
 * Fixes the blank canvas issue when only 1 sample is present by drawing circles for single points.
 */
@Composable
fun WaveformMonitor(
    history: List<Pair<Float, Float>>,
    threshold: Float,
    height: Dp = 172.dp,
    modifier: Modifier = Modifier
) {
    val peak = history.maxOfOrNull { maxOf(it.first, it.second) } ?: 0f
    val top = maxOf(peak * 1.25f, threshold * 1.5f, 30f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(14.dp))
            .background(AppColors.ChamberBg)
            .border(1.dp, AppColors.ChamberBorder, RoundedCornerShape(14.dp))
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 10.dp)
        ) {
            // Subtle horizontal reference gridlines
            listOf(0.25f, 0.5f, 0.75f).forEach { frac ->
                val y = size.height * frac
                drawLine(
                    color = Color(0xFF162033),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.dp.toPx()
                )
            }

            // Noise-floor dashed threshold line
            val thrY = (size.height * (1f - threshold / top)).coerceIn(0f, size.height)
            drawLine(
                color = AppColors.OfflineText.copy(alpha = 0.78f),
                start = Offset(0f, thrY),
                end = Offset(size.width, thrY),
                strokeWidth = 1.4.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f))
            )

            fun drawChannel(values: List<Float>, color: Color) {
                if (values.isEmpty()) return
                if (values.size == 1) {
                    val py = (size.height * (1f - values[0] / top)).coerceIn(0f, size.height)
                    val px = size.width - 6.dp.toPx()
                    drawCircle(color = color.copy(alpha = 0.35f), radius = 8.dp.toPx(), center = Offset(px, py))
                    drawCircle(color = color, radius = 3.5.dp.toPx(), center = Offset(px, py))
                    return
                }
                val p = Path()
                var lastPt = Offset.Zero
                values.forEachIndexed { i, y ->
                    val x = size.width * (i + 60 - values.size) / 59f
                    val py = (size.height * (1f - y / top)).coerceIn(0f, size.height)
                    lastPt = Offset(x, py)
                    if (i == 0) p.moveTo(x, py) else p.lineTo(x, py)
                }
                drawPath(p, color.copy(alpha = 0.25f), style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(p, color, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawCircle(color = color, radius = 3.dp.toPx(), center = lastPt)
            }

            drawChannel(history.map { it.first }, AppColors.AccentLeft)
            drawChannel(history.map { it.second }, AppColors.AccentRight)
        }

        // Top-right scale label
        Text(
            text = "0–${top.toInt()} RMS",
            color = AppColors.TextMuted,
            fontSize = 10.sp,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(horizontal = 10.dp, vertical = 6.dp)
        )
        // Bottom-left threshold caption
        Text(
            text = "THR ${"%.0f".format(threshold)}",
            color = AppColors.OfflineText.copy(alpha = 0.85f),
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = 10.dp, vertical = 6.dp)
        )
        if (history.isEmpty()) {
            Text(
                text = "Waiting for ESP32 audio stream…",
                color = AppColors.TextMuted,
                fontSize = 12.sp,
                modifier = Modifier.align(Alignment.Center)
            )
        }
    }
}

/**
 * Dashboard Hero Station Card mirroring the "Overhead Tank" / "Ground Tank" reference layout.
 */
@Composable
fun DashboardStationCard(
    vm: Vm,
    station: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val online = vm.online(station)
    val h = vm.history[station].orEmpty()
    val t = vm.test[station]
    val isHost = vm.host == station
    val lastLive = h.lastOrNull()
    val peak = h.maxOfOrNull { maxOf(it.first, it.second) } ?: 0f
    val thr = vm.threshold.toFloatOrNull() ?: 25f
    val top = maxOf(peak * 1.25f, thr * 1.5f, 30f)

    val startTs = t.num("startTs")
    val running = t?.get("running") == true
    val endTs = if (running) vm.now else t.num("endTs") ?: vm.now
    val elapsedMs = if (startTs != null && endTs >= startTs) (endTs - startTs) else null
    val rssi = vm.live[station].num("rssi")?.toInt()
    val liveTs = vm.live[station].num("ts")

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(AppColors.CardSurface)
            .border(1.dp, AppColors.CardBorder, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header row: Station title + optional Host tag + Online/Offline pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stationTitle(station),
                    style = MaterialTheme.typography.titleLarge
                )
                if (isHost) {
                    MiniTag("HOST", AppColors.AccentCyan)
                }
                if (running) {
                    MiniTag("TESTING", AppColors.OnlineText)
                }
            }
            StatusBadge(online = online)
        }

        // Live audio waveform chamber + vertical L/R level meters
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            WaveformMonitor(
                history = h,
                threshold = thr,
                height = 144.dp,
                modifier = Modifier.weight(1f)
            )

            Box(
                modifier = Modifier
                    .height(144.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(AppColors.ChamberBg)
                    .border(1.dp, AppColors.ChamberBorder, RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                VerticalAudioMeters(
                    leftRms = lastLive?.first,
                    rightRms = lastLive?.second,
                    threshold = thr,
                    topScale = top
                )
            }
        }

        // Progress metric row (mirrors "Volume   -- / 2000 L" + bar with glowing dot)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (elapsedMs != null) "Test Elapsed" else "Signal Level",
                    color = AppColors.TextSecondary,
                    fontSize = 12.sp
                )
                Text(
                    text = if (elapsedMs != null) "${formatClock(elapsedMs)} / 60:00"
                    else if (peak > 0f) "${"%.0f".format(peak)} / ${top.toInt()} RMS"
                    else "-- / ${top.toInt()} RMS",
                    color = AppColors.TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }
            val barProgress = if (elapsedMs != null) {
                (elapsedMs.toFloat() / TEST_MS.toFloat()).coerceIn(0f, 1f)
            } else {
                (peak / top).coerceIn(0f, 1f)
            }
            TelemetryProgressBar(
                progress = barProgress,
                color = if (running) AppColors.OnlineText else AppColors.AccentCyan
            )
        }

        // Bottom rounded telemetry pill (mirrors "Dist: -- cm | wifi -- dBm")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(AppColors.PillSurface)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "L: ${lastLive?.let { "%.1f".format(it.first) } ?: "--"}",
                    color = AppColors.AccentLeft,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "R: ${lastLive?.let { "%.1f".format(it.second) } ?: "--"}",
                    color = AppColors.AccentRight,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                val wifiTint = when {
                    !online -> AppColors.TextMuted
                    rssi == null -> AppColors.OnlineText
                    rssi >= -67 -> AppColors.OnlineText
                    rssi >= -79 -> AppColors.AccentAmber
                    else -> AppColors.OfflineText
                }
                Icon(
                    imageVector = if (online) AppIcons.WifiOn else AppIcons.WifiOff,
                    contentDescription = if (online) "Wi-Fi signal" else "Offline",
                    tint = wifiTint,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = if (online) rssi?.let { "$it dBm" } ?: "-- dBm" else formatAge(vm.now, liveTs),
                    color = if (online) AppColors.TextPrimary else AppColors.TextSecondary,
                    fontSize = 12.sp,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun TelemetryBottomBar(
    selectedTab: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val items = listOf(
        Triple("Dashboard", AppIcons.BatteryBolt, 0),
        Triple("Stations", AppIcons.Waveform, 1),
        Triple("Calibration", AppIcons.Settings, 2)
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(AppColors.BarSurface)
    ) {
        HorizontalDivider(thickness = 1.dp, color = AppColors.BarDivider)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { (label, icon, index) ->
                val selected = selectedTab == index
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelect(index) }
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(64.dp)
                            .height(34.dp)
                            .clip(RoundedCornerShape(50))
                            .background(if (selected) AppColors.AccentCyanSoft else Color.Transparent),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = if (selected) AppColors.AccentCyan else AppColors.TextSecondary,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Text(
                        text = label,
                        color = if (selected) AppColors.AccentCyan else AppColors.TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun SectionCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(AppColors.CardSurface)
            .border(1.dp, AppColors.CardBorder, RoundedCornerShape(20.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content
    )
}

@Composable
fun darkFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = AppColors.AccentCyan,
    unfocusedBorderColor = AppColors.CardBorder,
    disabledBorderColor = AppColors.ChamberBorder,
    focusedTextColor = AppColors.TextPrimary,
    unfocusedTextColor = AppColors.TextPrimary,
    disabledTextColor = AppColors.TextMuted,
    focusedLabelColor = AppColors.AccentCyan,
    unfocusedLabelColor = AppColors.TextSecondary,
    disabledLabelColor = AppColors.TextMuted,
    focusedContainerColor = AppColors.ChamberBg,
    unfocusedContainerColor = AppColors.ChamberBg,
    disabledContainerColor = AppColors.ChamberBg.copy(alpha = 0.5f),
    cursorColor = AppColors.AccentCyan
)
