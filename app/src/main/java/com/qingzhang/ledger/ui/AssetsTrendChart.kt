package com.qingzhang.ledger.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingzhang.ledger.data.AppData
import com.qingzhang.ledger.data.AssetMonthPoint
import com.qingzhang.ledger.data.assetTrend
import java.time.YearMonth
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * 资产管家「资产趋势」卡片：展示最近 6 / 12 个月每月末的全部资产、净资产、负债折线，
 * 点击图表可切换查看任意月份的数值。
 */
@Composable
fun AssetsTrendCard(data: AppData, modifier: Modifier = Modifier) {
    val nowMonth = YearMonth.now()
    var range by remember { mutableStateOf(6) }
    var selectedIndex by remember(range) { mutableStateOf(range - 1) }
    val points = remember(data.accounts, data.txns, range, nowMonth) {
        data.assetTrend(nowMonth, range)
    }
    val safeIndex = selectedIndex.coerceIn(0, (points.size - 1).coerceAtLeast(0))
    val selected = points.getOrNull(safeIndex)
    // 三条折线的颜色跟随当前配色，避免切到暖色 / 浅色主题后仍残留蓝紫
    val assetsColor = GreenC
    val netColor = PrimaryC
    val liabilitiesColor = RedC

    QCard(modifier = modifier, padding = 16.dp, radius = 24.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("资产趋势", color = TextMainC, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(2.dp))
                Text("每月末的全部资产、净资产与负债变化", color = TextFaintC, fontSize = 11.sp)
            }
            PillTabs(
                options = listOf(6 to "近6月", 12 to "近12月"),
                selected = range,
                onSelect = { range = it },
                modifier = Modifier.width(132.dp),
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            TrendLegendItem(assetsColor, "全部资产")
            TrendLegendItem(netColor, "净资产")
            TrendLegendItem(liabilitiesColor, "负债")
        }
        Spacer(Modifier.height(2.dp))
        AssetTrendChart(
            points = points,
            selectedIndex = safeIndex,
            onSelect = { selectedIndex = it },
            masked = data.hideAmounts,
            assetsColor = assetsColor,
            netColor = netColor,
            liabilitiesColor = liabilitiesColor,
            modifier = Modifier
                .fillMaxWidth()
                .height(212.dp),
        )
        if (selected != null) {
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    monthTitle(selected.ym, nowMonth),
                    color = TextMainC,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                if (selected.ym == nowMonth) {
                    Spacer(Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(PrimaryC.copy(alpha = 0.18f))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Text("本月", color = PrimaryC, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                    }
                }
                Spacer(Modifier.weight(1f))
                Text("点击图表可查看各月", color = TextFaintC, fontSize = 11.sp)
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TrendValueCell(
                    label = "全部资产",
                    cents = selected.totalAssetsCents,
                    dotColor = assetsColor,
                    valueColor = if (selected.totalAssetsCents < 0) liabilitiesColor else TextMainC,
                    masked = data.hideAmounts,
                    modifier = Modifier.weight(1f),
                )
                TrendValueCell(
                    label = "净资产",
                    cents = selected.netWorthCents,
                    dotColor = netColor,
                    valueColor = if (selected.netWorthCents < 0) liabilitiesColor else TextMainC,
                    masked = data.hideAmounts,
                    modifier = Modifier.weight(1f),
                )
                TrendValueCell(
                    label = "负债",
                    cents = selected.liabilitiesCents,
                    dotColor = liabilitiesColor,
                    valueColor = if (selected.liabilitiesCents > 0) liabilitiesColor else TextMainC,
                    masked = data.hideAmounts,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun TrendLegendItem(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color),
        )
        Spacer(Modifier.width(5.dp))
        Text(label, color = TextDimC, fontSize = 11.sp)
    }
}

@Composable
private fun TrendValueCell(
    label: String,
    cents: Long,
    dotColor: Color,
    valueColor: Color,
    masked: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Surface2C)
            .padding(horizontal = 9.dp, vertical = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
            Spacer(Modifier.width(4.dp))
            Text(label, color = TextDimC, fontSize = 11.sp, maxLines = 1)
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = if (masked) "¥ ••••" else formatMoney(cents),
            color = if (masked) TextDimC else valueColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun AssetTrendChart(
    points: List<AssetMonthPoint>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    masked: Boolean,
    assetsColor: Color,
    netColor: Color,
    liabilitiesColor: Color,
    modifier: Modifier = Modifier,
) {
    var chartWidth by remember { mutableStateOf(0) }
    val gridColor = TextMainC
    val dotFillColor = SurfaceC
    val axisColor = TextFaintC
    Canvas(
        modifier = modifier
            .onSizeChanged { chartWidth = it.width }
            .pointerInput(points, chartWidth) {
                if (points.isEmpty() || chartWidth <= 0) return@pointerInput
                detectTapGestures { pos ->
                    val left = 46.dp.toPx()
                    val right = 8.dp.toPx()
                    val w = (chartWidth - left - right).coerceAtLeast(1f)
                    val frac = ((pos.x - left) / w).coerceIn(0f, 1f)
                    val idx = if (points.size == 1) 0 else (frac * (points.size - 1)).roundToInt()
                    onSelect(idx)
                }
            },
    ) {
        val left = 46.dp.toPx()
        val right = 8.dp.toPx()
        val top = 14.dp.toPx()
        val bottom = 26.dp.toPx()
        val w = (size.width - left - right).coerceAtLeast(1f)
        val h = (size.height - top - bottom).coerceAtLeast(1f)
        val n = points.size
        if (n == 0) return@Canvas

        val allValues = points.flatMap { listOf(it.totalAssetsCents, it.netWorthCents, it.liabilitiesCents) }
        var rawMin = minOf(0L, allValues.minOrNull() ?: 0L).toDouble()
        var rawMax = maxOf(0L, allValues.maxOrNull() ?: 0L).toDouble()
        if (rawMax <= rawMin) rawMax = rawMin + 10_000.0 // 全为 0 时给出 100 元刻度跨度
        val step = niceAxisStep((rawMax - rawMin) / 3.0)
        val axisMin = floor(rawMin / step) * step
        var axisMax = ceil(rawMax / step) * step
        if (axisMax <= axisMin) axisMax = axisMin + step
        val axisSpan = (axisMax - axisMin).coerceAtLeast(1.0)

        fun xAt(i: Int): Float = if (n == 1) left + w / 2f else left + w * i / (n - 1)
        fun yAt(v: Double): Float = top + h - h * ((v - axisMin) / axisSpan).toFloat()

        // 横向网格线 + 左侧金额刻度
        val axisPaint = android.graphics.Paint().apply {
            color = axisColor.toArgb()
            textSize = 9.sp.toPx()
            isAntiAlias = true
            textAlign = android.graphics.Paint.Align.RIGHT
        }
        var tick = axisMin
        var guard = 0
        while (tick <= axisMax + step * 0.01 && guard < 12) {
            val y = yAt(tick)
            val isZero = abs(tick) < step * 0.01
            drawLine(
                color = gridColor.copy(alpha = if (isZero) 0.20f else 0.08f),
                start = Offset(left, y),
                end = Offset(size.width - right, y),
                strokeWidth = 1.dp.toPx(),
            )
            if (!masked) {
                drawContext.canvas.nativeCanvas.drawText(
                    formatAxisMoney(tick),
                    left - 6.dp.toPx(),
                    y + 3.dp.toPx(),
                    axisPaint,
                )
            }
            tick += step
            guard++
        }

        // 选中月份的竖向参考线
        val sel = selectedIndex.coerceIn(0, n - 1)
        val selX = xAt(sel)
        drawLine(
            color = gridColor.copy(alpha = 0.18f),
            start = Offset(selX, top),
            end = Offset(selX, top + h),
            strokeWidth = 1.dp.toPx(),
        )

        fun drawSeries(values: List<Long>, color: Color, strokeWidth: Float) {
            val path = Path()
            values.forEachIndexed { i, v ->
                val x = xAt(i)
                val y = yAt(v.toDouble())
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(
                path = path,
                color = color,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            values.forEachIndexed { i, v ->
                val center = Offset(xAt(i), yAt(v.toDouble()))
                if (i == sel) {
                    drawCircle(color = dotFillColor, radius = 5.6.dp.toPx(), center = center)
                    drawCircle(color = color, radius = 4.dp.toPx(), center = center)
                } else {
                    drawCircle(color = color, radius = 2.3.dp.toPx(), center = center)
                }
            }
        }

        drawSeries(points.map { it.liabilitiesCents }, liabilitiesColor, 2.dp.toPx())
        drawSeries(points.map { it.totalAssetsCents }, assetsColor, 3.2.dp.toPx())
        drawSeries(points.map { it.netWorthCents }, netColor, 2.2.dp.toPx())

        // x 轴月份刻度：6 个月时全部显示；12 个月时隔月显示并保留最后一个月
        val labelPaint = android.graphics.Paint().apply {
            color = axisColor.toArgb()
            textSize = 10.sp.toPx()
            isAntiAlias = true
            textAlign = android.graphics.Paint.Align.CENTER
        }
        val labelIndices = if (n <= 6) {
            points.indices.toList()
        } else {
            (0 until n step 2).filter { it < n - 2 } + (n - 1)
        }
        labelIndices.forEach { i ->
            val label = "${points[i].ym.monthValue}月"
            val half = labelPaint.measureText(label) / 2f
            val tx = xAt(i).coerceIn(half + 2f, size.width - half - 2f)
            drawContext.canvas.nativeCanvas.drawText(label, tx, size.height - 6.dp.toPx(), labelPaint)
        }
    }
}

private fun niceAxisStep(raw: Double): Double {
    if (raw <= 0.0 || raw.isNaN() || raw.isInfinite()) return 100.0
    val exp = floor(log10(raw))
    val base = 10.0.pow(exp)
    val frac = raw / base
    val nice = when {
        frac <= 1.0 -> 1.0
        frac <= 2.0 -> 2.0
        frac <= 2.5 -> 2.5
        frac <= 5.0 -> 5.0
        else -> 10.0
    }
    return nice * base
}

private fun formatAxisMoney(cents: Double): String {
    val absCents = abs(cents)
    return when {
        absCents < 1.0 -> "0"
        absCents >= 10_000_000_000.0 -> String.format(Locale.US, "%.1f亿", cents / 10_000_000_000.0)
        absCents >= 100_000_000.0 -> String.format(Locale.US, "%.1f万", cents / 1_000_000.0)
        else -> String.format(Locale.US, "¥%,.0f", cents / 100.0)
    }
}

private fun monthTitle(ym: YearMonth, now: YearMonth): String =
    if (ym.year == now.year) "${ym.monthValue}月" else "${ym.year}年${ym.monthValue}月"