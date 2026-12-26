package com.qingzhang.ledger.ui

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlin.math.abs

/** 账单图表里用到的轻量金额格式：1 万以内保留千分位，1 万以上显示 x.x万。 */
internal fun compactBillMoney(cents: Long): String {
    val yuan = abs(cents) / 100.0
    val sign = if (cents < 0) "-" else ""
    return when {
        yuan >= 10000.0 -> String.format(Locale.US, "%s¥%.1f万", sign, yuan / 10000.0)
        cents % 100 == 0L -> String.format(Locale.US, "%s¥%,d", sign, abs(cents) / 100)
        else -> String.format(Locale.US, "%s¥%,.1f", sign, yuan)
    }
}

/**
 * 分类占比环形扇形图：中间显示类型与合计。
 * slices 为（颜色, 金额）列表，调用方需保证 totalCents > 0。
 */
@Composable
internal fun CategoryDonutChart(
    slices: List<Pair<Color, Long>>,
    totalCents: Long,
    centerLabel: String,
    centerValue: String,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.size(152.dp), contentAlignment = Alignment.Center) {
        val sum = slices.sumOf { it.second }.coerceAtLeast(1L)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 20.dp.toPx()
            val inset = strokePx / 2f
            val arcTopLeft = Offset(inset, inset)
            val arcSize = Size(size.width - strokePx, size.height - strokePx)
            drawArc(
                color = Surface2C,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = strokePx),
            )
            if (slices.isEmpty()) return@Canvas
            var start = -90f
            if (slices.size == 1) {
                drawArc(
                    color = slices[0].first,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx),
                )
            } else {
                slices.forEach { (color, value) ->
                    val frac = value.toFloat() / sum.toFloat()
                    val sweep = (frac * 360f - 1.5f).coerceAtLeast(0f)
                    if (sweep > 0f) {
                        drawArc(
                            color = color,
                            startAngle = start,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = arcTopLeft,
                            size = arcSize,
                            style = Stroke(width = strokePx),
                        )
                    }
                    start += frac * 360f
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(centerLabel, color = TextDimC, fontSize = 11.sp)
            Text(
                centerValue,
                color = TextMainC,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

/** 每日支出/收入趋势折线图：网格 + 面积渐变 + 折线 + 最高点标注 + x 轴刻度。 */
@Composable
internal fun DailyTrendChart(
    points: List<Long>,
    ticks: List<Pair<Int, String>>,
    color: Color,
    masked: Boolean,
    modifier: Modifier = Modifier,
) {
    val maxVal = (points.maxOrNull() ?: 0L).coerceAtLeast(1L)
    val faintColor = TextFaintC
    val gridColor = TextMainC
    val faintArgb = faintColor.toArgb()
    val surfaceArgb = Bg.toArgb()
    Box(modifier = modifier.fillMaxWidth().height(200.dp)) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val left = 8.dp.toPx()
            val right = 8.dp.toPx()
            val top = 30.dp.toPx()
            val bottom = 26.dp.toPx()
            val w = size.width - left - right
            val h = size.height - top - bottom
            val n = points.size
            if (n == 0) return@Canvas
            for (i in 0..2) {
                val y = top + h * i / 2f
                drawLine(
                    color = gridColor.copy(alpha = if (i == 2) 0.12f else 0.06f),
                    start = Offset(left, y),
                    end = Offset(size.width - right, y),
                    strokeWidth = 1.dp.toPx(),
                )
            }
            fun xAt(i: Int) = if (n == 1) left + w / 2f else left + w * i / (n - 1)
            fun yAt(v: Long) = top + h - h * (v.toFloat() / maxVal.toFloat())

            val linePath = Path()
            points.forEachIndexed { i, v ->
                if (i == 0) linePath.moveTo(xAt(i), yAt(v)) else linePath.lineTo(xAt(i), yAt(v))
            }
            val areaPath = Path().apply {
                addPath(linePath)
                lineTo(xAt(n - 1), top + h)
                lineTo(xAt(0), top + h)
                close()
            }
            drawPath(
                path = areaPath,
                brush = Brush.verticalGradient(
                    colors = listOf(color.copy(alpha = 0.28f), color.copy(alpha = 0.0f)),
                    startY = top,
                    endY = top + h,
                ),
            )
            drawPath(
                path = linePath,
                color = color,
                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            val dotR = if (n > 16) 2.8.dp.toPx() else 4.dp.toPx()
            points.forEachIndexed { i, v ->
                drawCircle(color = color, radius = dotR, center = Offset(xAt(i), yAt(v)))
            }

            val maxPoint = points.maxOrNull() ?: 0L
            val maxIndex = points.indexOfFirst { it == maxPoint }
            if (!masked && maxPoint > 0L && maxIndex >= 0) {
                val mx = xAt(maxIndex)
                val my = yAt(points[maxIndex])
                drawCircle(color = color, radius = 5.5.dp.toPx(), center = Offset(mx, my))
                drawCircle(color = Color(surfaceArgb), radius = 2.4.dp.toPx(), center = Offset(mx, my))
                val paint = Paint().apply {
                    this.color = color.copy(alpha = 0.95f).toArgb()
                    textSize = 11.sp.toPx()
                    isFakeBoldText = true
                    textAlign = when {
                        maxIndex > n * 3 / 4 -> Paint.Align.RIGHT
                        maxIndex < n / 4 -> Paint.Align.LEFT
                        else -> Paint.Align.CENTER
                    }
                }
                val text = compactBillMoney(maxPoint)
                val tx = when (paint.textAlign) {
                    Paint.Align.RIGHT -> mx + 10.dp.toPx()
                    Paint.Align.LEFT -> mx - 4.dp.toPx()
                    else -> mx
                }
                drawContext.canvas.nativeCanvas.drawText(
                    text,
                    tx,
                    (my - 10.dp.toPx()).coerceAtLeast(16.dp.toPx()),
                    paint,
                )
            }

            val axisPaint = Paint().apply {
                this.color = faintArgb
                textSize = 10.sp.toPx()
                isAntiAlias = true
                textAlign = Paint.Align.CENTER
            }
            ticks.forEach { (idx, label) ->
                if (idx in points.indices) {
                    val tw = axisPaint.measureText(label) / 2f
                    val tx = xAt(idx).coerceIn(tw + 2f, size.width - tw - 2f)
                    drawContext.canvas.nativeCanvas.drawText(label, tx, size.height - 6.dp.toPx(), axisPaint)
                }
            }
        }
    }
}

/** 近 6 个月对比柱状图，最后一根为当前选中月份并高亮。 */
@Composable
internal fun MonthCompareBarChart(
    values: List<Long>,
    labels: List<String>,
    accent: Color,
    selectedIndex: Int,
    masked: Boolean,
    modifier: Modifier = Modifier,
) {
    val gridColor = TextMainC
    val mainColor = TextMainC
    val dimColor = TextDimC
    val faintColor = TextFaintC
    Box(modifier = modifier.fillMaxWidth().height(208.dp)) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val left = 10.dp.toPx()
            val right = 10.dp.toPx()
            val top = 30.dp.toPx()
            val bottom = 26.dp.toPx()
            val w = size.width - left - right
            val h = size.height - top - bottom
            val n = values.size
            if (n == 0) return@Canvas
            val maxVal = (values.maxOrNull() ?: 0L).coerceAtLeast(1L)
            val cellW = w / n
            drawLine(
                color = gridColor.copy(alpha = 0.10f),
                start = Offset(left, top + h),
                end = Offset(size.width - right, top + h),
                strokeWidth = 1.dp.toPx(),
            )
            val paint = Paint().apply {
                isAntiAlias = true
                textAlign = Paint.Align.CENTER
                textSize = 10.sp.toPx()
            }
            values.forEachIndexed { i, v ->
                val barW = cellW * 0.44f
                val cx = left + cellW * i + cellW / 2f
                val ratio = v.toFloat() / maxVal.toFloat()
                val rawH = h * ratio
                val barH = if (v == 0L) 3.dp.toPx() else rawH.coerceAtLeast(6.dp.toPx())
                val topY = top + h - barH
                val barColor = when {
                    v == 0L -> gridColor.copy(alpha = 0.10f)
                    i == selectedIndex -> accent
                    else -> accent.copy(alpha = 0.34f)
                }
                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(cx - barW / 2f, topY),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(barW / 2f, barW / 2f),
                )
                if (!masked) {
                    paint.color = if (i == selectedIndex) accent.toArgb() else dimColor.toArgb()
                    paint.isFakeBoldText = i == selectedIndex
                    drawContext.canvas.nativeCanvas.drawText(
                        compactBillMoney(v),
                        cx,
                        (topY - 6.dp.toPx()).coerceAtLeast(14.dp.toPx()),
                        paint,
                    )
                }
                paint.color = if (i == selectedIndex) mainColor.toArgb() else faintColor.toArgb()
                paint.isFakeBoldText = i == selectedIndex
                drawContext.canvas.nativeCanvas.drawText(
                    labels.getOrElse(i) { "" },
                    cx,
                    size.height - 6.dp.toPx(),
                    paint,
                )
            }
        }
    }
}