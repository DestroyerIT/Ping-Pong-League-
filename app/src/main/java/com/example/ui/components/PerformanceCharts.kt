package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.EloPoint
import com.example.model.MatchDeltaPoint
import com.example.ui.theme.LocalPingPongColors
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun EloTrendLineChart(
    points: List<EloPoint>,
    modifier: Modifier = Modifier
) {
    val pingPongColors = LocalPingPongColors.current
    val primaryLine = pingPongColors.player2Accent
    val winColor = pingPongColors.winPositive
    val lossColor = pingPongColors.lossNegative
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val surfaceBg = MaterialTheme.colorScheme.surfaceVariant
    val textSecondary = MaterialTheme.colorScheme.onSurfaceVariant

    var selectedIdx by remember(points) { mutableIntStateOf((points.size - 1).coerceAtLeast(0)) }
    var animateIn by remember(points) { mutableStateOf(false) }
    LaunchedEffect(points) { animateIn = true }
    val progress by animateFloatAsState(
        targetValue = if (animateIn) 1f else 0f,
        animationSpec = tween(durationMillis = 650),
        label = "eloChartAnim"
    )

    Surface(
        color = surfaceBg,
        shape = RoundedCornerShape(20.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, gridColor, RoundedCornerShape(20.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Evolución de Rating ELO",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Toca cualquier punto para ver el partido",
                        style = MaterialTheme.typography.bodyMedium,
                        color = textSecondary
                    )
                }
                val selected = points.getOrNull(selectedIdx)
                if (selected != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = "${selected.eloAfter} ELO",
                            style = MaterialTheme.typography.labelLarge,
                            color = primaryLine,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            if (points.size <= 1) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Juega al menos 1 partido para graficar tu curva ELO.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = textSecondary
                    )
                }
            } else {
                val minElo = (points.minOf { it.eloAfter } - 25).coerceAtMost(980)
                val maxElo = (points.maxOf { it.eloAfter } + 25).coerceAtLeast(1020)
                val range = (maxElo - minElo).coerceAtLeast(40).toFloat()

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(175.dp)
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(points) {
                                detectTapGestures { offset ->
                                    val padLeft = 18f
                                    val padRight = 18f
                                    val usableW = (size.width - padLeft - padRight).coerceAtLeast(1f)
                                    val step = usableW / (points.size - 1).coerceAtLeast(1)
                                    val tapped = ((offset.x - padLeft) / step).roundToInt()
                                        .coerceIn(0, points.lastIndex)
                                    selectedIdx = tapped
                                }
                            }
                    ) {
                        val padLeft = 18f
                        val padRight = 18f
                        val padTop = 18f
                        val padBottom = 18f
                        val chartW = (size.width - padLeft - padRight).coerceAtLeast(1f)
                        val chartH = (size.height - padTop - padBottom).coerceAtLeast(1f)

                        // Baseline 1000 dashed line
                        if (1000 in minElo..maxElo) {
                            val yBase = padTop + chartH * (1f - (1000 - minElo) / range)
                            drawLine(
                                color = gridColor,
                                start = Offset(padLeft, yBase),
                                end = Offset(size.width - padRight, yBase),
                                strokeWidth = 2f,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f))
                            )
                        }

                        // Horizontal subtle grid
                        listOf(0.25f, 0.5f, 0.75f).forEach { frac ->
                            val y = padTop + chartH * frac
                            drawLine(
                                color = gridColor.copy(alpha = 0.45f),
                                start = Offset(padLeft, y),
                                end = Offset(size.width - padRight, y),
                                strokeWidth = 1f
                            )
                        }

                        val coords = points.mapIndexed { i, pt ->
                            val x = padLeft + (chartW * i.toFloat() / (points.size - 1))
                            val targetY = padTop + chartH * (1f - (pt.eloAfter - minElo) / range)
                            val y = (padTop + chartH * 0.5f) + (targetY - (padTop + chartH * 0.5f)) * progress
                            Offset(x, y)
                        }

                        val linePath = Path().apply {
                            coords.forEachIndexed { idx, pt ->
                                if (idx == 0) moveTo(pt.x, pt.y)
                                else {
                                    val prev = coords[idx - 1]
                                    val cx = (prev.x + pt.x) / 2f
                                    cubicTo(cx, prev.y, cx, pt.y, pt.x, pt.y)
                                }
                            }
                        }

                        val fillPath = Path().apply {
                            addPath(linePath)
                            lineTo(coords.last().x, padTop + chartH)
                            lineTo(coords.first().x, padTop + chartH)
                            close()
                        }

                        drawPath(
                            path = fillPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    primaryLine.copy(alpha = 0.30f),
                                    Color.Transparent
                                ),
                                startY = padTop,
                                endY = padTop + chartH
                            )
                        )

                        drawPath(
                            path = linePath,
                            color = primaryLine,
                            style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )

                        coords.forEachIndexed { idx, pt ->
                            val pointData = points[idx]
                            val nodeColor = when {
                                idx == 0 -> textSecondary
                                pointData.won -> winColor
                                else -> lossColor
                            }
                            if (idx == selectedIdx) {
                                drawCircle(
                                    color = nodeColor.copy(alpha = 0.25f),
                                    radius = 18f,
                                    center = pt
                                )
                            }
                            drawCircle(
                                color = surfaceBg,
                                radius = if (idx == selectedIdx) 9f else 6f,
                                center = pt
                            )
                            drawCircle(
                                color = nodeColor,
                                radius = if (idx == selectedIdx) 6.5f else 4.5f,
                                center = pt
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                val sel = points.getOrNull(selectedIdx)
                if (sel != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (sel.matchIndex == 0) "Rating inicial" else "vs ${sel.opponentName} (${sel.setScoreLabel})",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val deltaStr = when {
                            sel.matchIndex == 0 -> "Base 1000"
                            sel.delta >= 0 -> "+${sel.delta} ELO"
                            else -> "${sel.delta} ELO"
                        }
                        Text(
                            text = deltaStr,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = when {
                                sel.matchIndex == 0 -> textSecondary
                                sel.delta >= 0 -> winColor
                                else -> lossColor
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PointDiffBarChart(
    diffs: List<MatchDeltaPoint>,
    modifier: Modifier = Modifier
) {
    val pingPongColors = LocalPingPongColors.current
    val winColor = pingPongColors.winPositive
    val lossColor = pingPongColors.lossNegative
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val surfaceBg = MaterialTheme.colorScheme.surfaceVariant
    val textSecondary = MaterialTheme.colorScheme.onSurfaceVariant

    var selectedIdx by remember(diffs) { mutableIntStateOf((diffs.size - 1).coerceAtLeast(0)) }

    Surface(
        color = surfaceBg,
        shape = RoundedCornerShape(20.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, gridColor, RoundedCornerShape(20.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Diferencia de Puntos (Últimos partidos)",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Margen de puntos a favor (+) o en contra (-)",
                style = MaterialTheme.typography.bodyMedium,
                color = textSecondary
            )
            Spacer(Modifier.height(14.dp))

            if (diffs.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Sin partidos registrados todavía.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = textSecondary
                    )
                }
            } else {
                val maxAbs = diffs.maxOf { abs(it.pointDiff) }.coerceAtLeast(5).toFloat()

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .pointerInput(diffs) {
                            detectTapGestures { offset ->
                                val slotW = size.width / diffs.size.coerceAtLeast(1)
                                selectedIdx = (offset.x / slotW).toInt().coerceIn(0, diffs.lastIndex)
                            }
                        }
                ) {
                    val midY = size.height / 2f
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, midY),
                        end = Offset(size.width, midY),
                        strokeWidth = 2f
                    )
                    val slotW = size.width / diffs.size.coerceAtLeast(1)
                    val barW = (slotW * 0.56f).coerceIn(10f, 36f)
                    val maxHalfH = (size.height / 2f) - 10f

                    diffs.forEachIndexed { idx, item ->
                        val ratio = (abs(item.pointDiff) / maxAbs).coerceIn(0.08f, 1f)
                        val barH = maxHalfH * ratio
                        val x = idx * slotW + (slotW - barW) / 2f
                        val y = if (item.pointDiff >= 0) midY - barH else midY
                        val barColor = if (item.pointDiff >= 0) winColor else lossColor
                        val alpha = if (idx == selectedIdx) 1f else 0.72f

                        drawRoundRect(
                            color = barColor.copy(alpha = alpha),
                            topLeft = Offset(x, y),
                            size = Size(barW, barH),
                            cornerRadius = CornerRadius(8f, 8f)
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                val sel = diffs.getOrNull(selectedIdx)
                if (sel != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "vs ${sel.opponentName} (${sel.setScoreLabel})",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val diffText = if (sel.pointDiff >= 0) "+${sel.pointDiff} pts" else "${sel.pointDiff} pts"
                        Text(
                            text = diffText,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (sel.pointDiff >= 0) winColor else lossColor
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun WinSetDonutChart(
    wins: Int,
    losses: Int,
    setsWon: Int,
    setsLost: Int,
    modifier: Modifier = Modifier
) {
    val pingPongColors = LocalPingPongColors.current
    val totalMatches = wins + losses
    val winPct = if (totalMatches == 0) 0 else ((wins.toFloat() / totalMatches) * 100).roundToInt()
    val winSweep by animateFloatAsState(
        targetValue = if (totalMatches == 0) 0f else (wins.toFloat() / totalMatches) * 360f,
        animationSpec = tween(700),
        label = "donutAnim"
    )

    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(20.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Box(
                modifier = Modifier.size(104.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stroke = 16f
                    drawArc(
                        color = pingPongColors.lossNegative.copy(alpha = if (totalMatches == 0) 0.2f else 0.85f),
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                    if (winSweep > 0f) {
                        drawArc(
                            color = pingPongColors.winPositive,
                            startAngle = -90f,
                            sweepAngle = winSweep,
                            useCenter = false,
                            style = Stroke(width = stroke, cap = StrokeCap.Round)
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "$winPct%",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Victorias",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LegendStatRow(
                    dotColor = pingPongColors.winPositive,
                    label = "Partidos ganados",
                    value = "$wins"
                )
                LegendStatRow(
                    dotColor = pingPongColors.lossNegative,
                    label = "Partidos perdidos",
                    value = "$losses"
                )
                LegendStatRow(
                    dotColor = pingPongColors.goldLeader,
                    label = "Sets (G / P)",
                    value = "$setsWon / $setsLost"
                )
            }
        }
    }
}

@Composable
private fun LegendStatRow(dotColor: Color, label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold
        )
    }
}
