package com.qingzhang.ledger.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingzhang.ledger.AppViewModel
import com.qingzhang.ledger.data.AppData
import com.qingzhang.ledger.data.Txn
import com.qingzhang.ledger.data.TxnType
import com.qingzhang.ledger.data.accountName
import com.qingzhang.ledger.data.categoryColor
import com.qingzhang.ledger.data.categoryEmoji
import com.qingzhang.ledger.data.categoryName
import com.qingzhang.ledger.data.localDate
import com.qingzhang.ledger.data.txnsInMonth
import java.time.LocalDate
import java.time.YearMonth

private data class BillCatSlice(
    val cid: String,
    val name: String,
    val emoji: String,
    val colorArgb: Long,
    val amount: Long,
)

/**
 * 月账单明细：支出 / 收入切换，包含分类占比扇形图、单笔排行、每日趋势、与前 5 个月对比；
 * 支出页额外保留月度预算进度。
 */
@Composable
fun BillMonthScreen(
    vm: AppViewModel,
    year: Int,
    month: Int,
    onBack: () -> Unit,
    onOpenTxn: (String) -> Unit,
) {
    val data by vm.data.collectAsState()
    val ym = remember(year, month) { YearMonth.of(year, month) }
    var type by remember { mutableStateOf(TxnType.EXPENSE) }
    val today = remember { LocalDate.now() }
    val nowYm = remember { YearMonth.now() }
    val masked = data.hideAmounts

    val monthTxns = remember(data.txns, ym) { data.txnsInMonth(ym) }
    val income = remember(monthTxns) { monthTxns.filter { it.type == TxnType.INCOME }.sumOf { it.amountCents } }
    val expense = remember(monthTxns) { monthTxns.filter { it.type == TxnType.EXPENSE }.sumOf { it.amountCents } }
    val balance = income - expense

    val typeLabel = if (type == TxnType.EXPENSE) "支出" else "收入"
    val accent = if (type == TxnType.EXPENSE) PrimaryC else GreenC
    val matched = remember(monthTxns, type) { monthTxns.filter { it.type == type } }
    val total = remember(matched) { matched.sumOf { it.amountCents } }
    val maxSingle = remember(matched) { matched.maxOfOrNull { it.amountCents } ?: 0L }
    val avgCents = if (matched.isNotEmpty()) total / matched.size else 0L

    val daysInMonth = ym.lengthOfMonth()
    val daily = remember(matched, daysInMonth) {
        (1..daysInMonth).map { d -> matched.filter { it.localDate().dayOfMonth == d }.sumOf { it.amountCents } }
    }
    val compareMonths = remember(ym) { (5 downTo 0).map { ym.minusMonths(it.toLong()) } }
    val compareValues = remember(data.txns, compareMonths, type) {
        compareMonths.map { m -> data.txnsInMonth(m).filter { it.type == type }.sumOf { it.amountCents } }
    }
    val budget = data.monthlyBudgetCents

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Bg)
            .background(
                Brush.verticalGradient(
                    0f to GlowIndigo.copy(alpha = 0.85f),
                    0.28f to GlowIndigo.copy(alpha = 0.30f),
                    0.50f to Bg.copy(alpha = 0f),
                )
            ),
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            BackHeader(title = "${year}年${month}月账单", onBack = onBack)
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                BillSummaryCard(
                    label = if (ym == nowYm) "本月结余" else "${month}月结余",
                    balance = balance,
                    income = income,
                    expense = expense,
                    incomeLabel = "收入",
                    expenseLabel = "支出",
                    masked = masked,
                )
            }
            item {
                PillTabs(
                    options = listOf(TxnType.EXPENSE to "支出", TxnType.INCOME to "收入"),
                    selected = type,
                    onSelect = { type = it },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            item {
                TypeOverviewCard(
                    month = month,
                    typeLabel = typeLabel,
                    total = total,
                    count = matched.size,
                    avgCents = avgCents,
                    maxSingle = maxSingle,
                    masked = masked,
                )
            }
            item {
                CategoryShareCard(
                    data = data,
                    txns = matched,
                    total = total,
                    typeLabel = typeLabel,
                    masked = masked,
                )
            }
            item {
                TopTransactionsCard(
                    data = data,
                    txns = matched,
                    typeLabel = typeLabel,
                    masked = masked,
                    onOpenTxn = onOpenTxn,
                )
            }
            item {
                DailyTrendCard(
                    daily = daily,
                    typeLabel = typeLabel,
                    accent = accent,
                    masked = masked,
                )
            }
            item {
                CompareMonthsCard(
                    values = compareValues,
                    months = compareMonths,
                    typeLabel = typeLabel,
                    accent = accent,
                    masked = masked,
                )
            }
            if (type == TxnType.EXPENSE) {
                item {
                    BudgetProgressCard(
                        ym = ym,
                        monthExpense = expense,
                        budget = budget,
                        today = today,
                        masked = masked,
                    )
                }
            }
        }
    }
}

@Composable
private fun TypeOverviewCard(
    month: Int,
    typeLabel: String,
    total: Long,
    count: Int,
    avgCents: Long,
    maxSingle: Long,
    masked: Boolean,
) {
    QCard(padding = 18.dp) {
        Text("${month}月${typeLabel}合计", color = TextDimC, fontSize = 13.sp)
        Spacer(Modifier.height(6.dp))
        if (masked) {
            MaskedAmount(intSize = 32.sp)
        } else {
            SplitAmount(
                cents = total,
                color = if (typeLabel == "收入") GreenC else TextMainC,
                intSize = 32.sp,
            )
        }
        Spacer(Modifier.height(14.dp))
        Row {
            BillMiniStat("笔数", "${count} 笔", TextMainC, Modifier.weight(1f))
            BillMiniStat("平均值", if (masked) "¥ ••••" else formatMoney(avgCents), TextMainC, Modifier.weight(1f))
            BillMiniStat("最高单笔", if (masked) "¥ ••••" else formatMoney(maxSingle), TextMainC, Modifier.weight(1f))
        }
    }
}

@Composable
private fun BillMiniStat(label: String, value: String, valueColor: Color, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(label, color = TextDimC, fontSize = 12.sp)
        Spacer(Modifier.height(4.dp))
        Text(value, color = valueColor, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun CategoryShareCard(
    data: AppData,
    txns: List<Txn>,
    total: Long,
    typeLabel: String,
    masked: Boolean,
) {
    val slices = remember(txns, data.categories) {
        txns.groupBy { it.categoryId ?: "__none__" }
            .map { (cid, list) ->
                BillCatSlice(
                    cid = cid,
                    name = data.categoryName(cid.takeUnless { it == "__none__" }),
                    emoji = data.categoryEmoji(cid.takeUnless { it == "__none__" }),
                    colorArgb = if (cid == "__none__") 0xFF8B93A7L else data.categoryColor(cid),
                    amount = list.sumOf { it.amountCents },
                )
            }
            .sortedByDescending { it.amount }
    }
    QCard(padding = 18.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${typeLabel}分类占比", color = TextMainC, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            if (slices.isNotEmpty() && total > 0L) {
                Text("共 ${slices.size} 类", color = TextDimC, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(10.dp))
        if (slices.isEmpty() || total <= 0L) {
            EmptyHint("这个月还没有${typeLabel}记录")
        } else {
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                CategoryDonutChart(
                    slices = slices.map { it.colorArgb.toComposeColor() to it.amount },
                    totalCents = total,
                    centerLabel = typeLabel,
                    centerValue = if (masked) "¥ ••••" else compactBillMoney(total),
                    modifier = Modifier.size(160.dp),
                )
            }
            Spacer(Modifier.height(16.dp))
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                slices.chunked(2).forEach { rowSlices ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        rowSlices.forEach { slice ->
                            CategoryLegendItem(
                                slice = slice,
                                total = total,
                                masked = masked,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (rowSlices.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryLegendItem(
    slice: BillCatSlice,
    total: Long,
    masked: Boolean,
    modifier: Modifier = Modifier,
) {
    val pctTenth = if (total > 0L) slice.amount * 1000 / total else 0L
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(slice.colorArgb.toComposeColor()),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = slice.name,
            color = TextMainC,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(4.dp))
        Text(formatPercentTenth(pctTenth), color = TextDimC, fontSize = 11.sp)
        Spacer(Modifier.width(6.dp))
        Text(
            text = if (masked) "••••" else formatMoney(slice.amount),
            color = TextMainC,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

@Composable
private fun TopTransactionsCard(
    data: AppData,
    txns: List<Txn>,
    typeLabel: String,
    masked: Boolean,
    onOpenTxn: (String) -> Unit,
) {
    val isExpense = typeLabel == "支出"
    val ranked = remember(txns) { txns.sortedByDescending { it.amountCents }.take(10) }
    QCard(padding = 18.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("单笔${typeLabel}排行", color = TextMainC, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            if (txns.isNotEmpty()) {
                Text(
                    if (txns.size > 10) "前 10 笔 / 共 ${txns.size} 笔" else "共 ${txns.size} 笔",
                    color = TextDimC,
                    fontSize = 12.sp,
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        if (ranked.isEmpty()) {
            EmptyHint("这个月还没有${typeLabel}记录")
        } else {
            ranked.forEachIndexed { index, t ->
                val rankColor = when (index) {
                    0 -> AmberC
                    1 -> Color(0xFFB8C0D9)
                    2 -> Color(0xFFE09A6C)
                    else -> TextDimC
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onOpenTxn(t.id) }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(if (index < 3) rankColor.copy(alpha = 0.18f) else Surface2C),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("${index + 1}", color = rankColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.width(10.dp))
                    EmojiBadge(data.categoryEmoji(t.categoryId), data.categoryColor(t.categoryId), 38.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = data.categoryName(t.categoryId),
                            color = TextMainC,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(2.dp))
                        val d = t.localDate()
                        val sub = buildString {
                            append("${d.monthValue}月${d.dayOfMonth}日")
                            if (t.note.isNotBlank()) append(" · ${t.note}") else append(" · ${data.accountName(t.accountId)}")
                        }
                        Text(
                            text = sub,
                            color = TextFaintC,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (masked) "¥ ••••" else (if (isExpense) "-" else "+") + formatMoney(t.amountCents),
                        color = if (isExpense) TextMainC else GreenC,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                if (index != ranked.lastIndex) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(start = 34.dp)
                            .height(1.dp)
                            .background(LineC.copy(alpha = 0.5f)),
                    )
                }
            }
        }
    }
}

@Composable
private fun DailyTrendCard(
    daily: List<Long>,
    typeLabel: String,
    accent: Color,
    masked: Boolean,
) {
    val maxVal = daily.maxOrNull() ?: 0L
    val n = daily.size
    val ticks = remember(n) {
        if (n <= 0) emptyList()
        else listOf(0, n / 4, n / 2, n * 3 / 4, n - 1).distinct().map { i -> i to "${i + 1}日" }
    }
    QCard(padding = 18.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("每日${typeLabel}趋势", color = TextMainC, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            if (maxVal > 0L && !masked) {
                Text("最高 ${formatMoney(maxVal)}", color = TextDimC, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(8.dp))
        if (maxVal <= 0L) {
            EmptyHint("这个月还没有${typeLabel}记录")
        } else {
            DailyTrendChart(
                points = daily,
                ticks = ticks,
                color = accent,
                masked = masked,
            )
        }
    }
}

@Composable
private fun CompareMonthsCard(
    values: List<Long>,
    months: List<YearMonth>,
    typeLabel: String,
    accent: Color,
    masked: Boolean,
) {
    val prevAvg = remember(values) {
        if (values.size >= 2) values.dropLast(1).sum() / (values.size - 1) else 0L
    }
    QCard(padding = 18.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("月${typeLabel}对比", color = TextMainC, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            if (!masked) {
                Text(
                    "本月 ${compactBillMoney(values.lastOrNull() ?: 0L)}",
                    color = accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        MonthCompareBarChart(
            values = values,
            labels = months.map { "${it.monthValue}月" },
            accent = accent,
            selectedIndex = values.lastIndex,
            masked = masked,
        )
        Spacer(Modifier.height(2.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (masked) "前5个月月均 ¥ ••••" else "前5个月月均 ${formatMoney(prevAvg)}",
                color = TextDimC,
                fontSize = 12.sp,
            )
            Spacer(Modifier.weight(1f))
            Text("近6个月", color = TextFaintC, fontSize = 11.sp)
        }
    }
}

@Composable
private fun BudgetProgressCard(
    ym: YearMonth,
    monthExpense: Long,
    budget: Long,
    today: LocalDate,
    masked: Boolean,
) {
    val nowYm = remember { YearMonth.now() }
    QCard(padding = 18.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (budget > 0L) "预算  ${if (masked) "¥ ••••" else formatMoney(budget)}/月" else "预算",
                color = TextDimC,
                fontSize = 14.sp,
                modifier = Modifier.weight(1f),
            )
            if (budget > 0L) {
                val pctTenth = monthExpense * 1000 / budget
                Text(
                    if (masked) "••" else formatPercentTenth(pctTenth),
                    color = if (pctTenth >= 1000) RedC else AmberC,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        if (budget <= 0L) {
            Text("还没有设置每月预算，可在「设置」里填写", color = TextFaintC, fontSize = 13.sp)
        } else {
            val r = (monthExpense.toFloat() / budget.toFloat()).coerceIn(0f, 1f)
            val over = monthExpense > budget
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(12.dp)
                    .clip(CircleShape)
                    .background(Surface3C),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(r.coerceAtLeast(0.02f))
                        .height(12.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.horizontalGradient(
                                if (over) listOf(Color(0xFFF87171), Color(0xFFE05555))
                                else listOf(Color(0xFFF7B733), Color(0xFFF5A524))
                            )
                        ),
                )
            }
            Spacer(Modifier.height(10.dp))
            val remain = budget - monthExpense
            if (remain >= 0L) {
                val daysLeft = if (ym == nowYm) {
                    (ym.lengthOfMonth() - today.dayOfMonth + 1).coerceAtLeast(1)
                } else ym.lengthOfMonth()
                val remainText = if (masked) "¥ ••••" else formatMoney(remain)
                val dailyText = if (masked) "¥ ••••" else formatMoney(remain / daysLeft)
                Text(
                    text = if (ym > nowYm) "整月可用 $remainText · 每天可花 $dailyText"
                    else "还剩 $remainText · 每天可花 $dailyText",
                    color = TextDimC,
                    fontSize = 13.sp,
                )
            } else {
                Text(
                    text = if (masked) "已超支 ¥ ••••" else "已超支 ${formatMoney(-remain)}",
                    color = RedC,
                    fontSize = 13.sp,
                )
            }
        }
    }
}