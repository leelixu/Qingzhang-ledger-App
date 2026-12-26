package com.qingzhang.ledger.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingzhang.ledger.AppViewModel
import com.qingzhang.ledger.data.AppData
import com.qingzhang.ledger.data.TxnType
import com.qingzhang.ledger.data.expenseInMonth
import com.qingzhang.ledger.data.incomeInMonth
import com.qingzhang.ledger.data.localDate
import java.time.LocalDate
import java.time.YearMonth

internal fun AppData.yearIncomeTotal(year: Int): Long =
    txns.filter { it.type == TxnType.INCOME && it.localDate().year == year }.sumOf { it.amountCents }

internal fun AppData.yearExpenseTotal(year: Int): Long =
    txns.filter { it.type == TxnType.EXPENSE && it.localDate().year == year }.sumOf { it.amountCents }

/**
 * 账单页（原「报告」）：顶部切换「月账单 / 年账单」。
 * 月账单：年份切换 + 年结余汇总 + 12 个月（月收入 / 月支出 / 月结余）列表，点击进入月账单明细。
 * 年账单：总结余 + 每年（年收入 / 年支出 / 年结余）列表。
 */
@Composable
fun BillScreen(vm: AppViewModel, onOpenMonth: (YearMonth) -> Unit, bottomInset: Dp = 0.dp) {
    val data by vm.data.collectAsState()
    val today = remember { LocalDate.now() }
    val currentYm = remember { YearMonth.now() }
    var tab by remember { mutableStateOf(0) } // 0 月账单 / 1 年账单
    var year by remember { mutableStateOf(today.year) }
    val masked = data.hideAmounts

    val allYears = remember(data.txns, today.year) {
        (data.txns.map { it.localDate().year } + today.year).distinct().sortedDescending()
    }
    val yearIncome = data.yearIncomeTotal(year)
    val yearExpense = data.yearExpenseTotal(year)
    val allIncome = data.txns.filter { it.type == TxnType.INCOME }.sumOf { it.amountCents }
    val allExpense = data.txns.filter { it.type == TxnType.EXPENSE }.sumOf { it.amountCents }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Bg)
            .background(
                Brush.verticalGradient(
                    0f to GlowIndigo.copy(alpha = 0.90f),
                    0.30f to GlowIndigo.copy(alpha = 0.32f),
                    0.55f to Bg.copy(alpha = 0f),
                )
            ),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 20.dp + bottomInset),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { PageTitle(title = "账单") }

        item {
            PillTabs(
                options = listOf(0 to "月账单", 1 to "年账单"),
                selected = tab,
                onSelect = { tab = it },
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (tab == 0) {
            item {
                YearStepper(
                    year = year,
                    currentYear = today.year,
                    onChange = { year = it },
                )
            }
            item {
                BillSummaryCard(
                    label = "${year}年结余",
                    balance = yearIncome - yearExpense,
                    income = yearIncome,
                    expense = yearExpense,
                    incomeLabel = "年收入",
                    expenseLabel = "年支出",
                    masked = masked,
                )
            }
            item {
                MonthBillTable(
                    year = year,
                    data = data,
                    currentYm = currentYm,
                    masked = masked,
                    onOpenMonth = onOpenMonth,
                )
            }
        } else {
            item {
                BillSummaryCard(
                    label = "总结余",
                    balance = allIncome - allExpense,
                    income = allIncome,
                    expense = allExpense,
                    incomeLabel = "总收入",
                    expenseLabel = "总支出",
                    masked = masked,
                )
            }
            item {
                YearBillTable(
                    years = allYears,
                    data = data,
                    currentYear = today.year,
                    masked = masked,
                    onOpenYear = { y ->
                        year = y
                        tab = 0
                    },
                )
            }
        }
    }
}

@Composable
private fun YearStepper(year: Int, currentYear: Int, onChange: (Int) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("${year}年", color = TextMainC, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        if (year == currentYear) {
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(PrimaryC.copy(alpha = 0.16f))
                    .padding(horizontal = 7.dp, vertical = 3.dp),
            ) {
                Text("今年", color = PrimaryC, fontSize = 10.sp, fontWeight = FontWeight.Medium)
            }
        }
        Spacer(Modifier.weight(1f))
        CircleIconButton(
            icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
            contentDescription = "上一年",
            onClick = { onChange(year - 1) },
            size = 38.dp,
            bg = SurfaceC,
        )
        Spacer(Modifier.width(8.dp))
        CircleIconButton(
            icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = "下一年",
            onClick = { onChange(year + 1) },
            size = 38.dp,
            bg = SurfaceC,
        )
    }
}

/** 账单汇总渐变卡：大号结余 + 收入 / 支出两列 */
@Composable
internal fun BillSummaryCard(
    label: String,
    balance: Long,
    income: Long,
    expense: Long,
    incomeLabel: String,
    expenseLabel: String,
    masked: Boolean,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.linearGradient(listOf(SummaryStartC, SummaryEndC)))
            .border(1.dp, Color.White.copy(alpha = 0.10f), shape)
            .padding(20.dp),
    ) {
        Text(label, color = Color.White.copy(alpha = 0.72f), fontSize = 13.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(5.dp))
        if (masked) {
            Text("¥ •••••", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Bold)
        } else {
            SplitAmount(
                cents = balance,
                color = if (balance < 0) Color(0xFFFFA6A6) else Color.White,
                intSize = 34.sp,
            )
        }
        Spacer(Modifier.height(14.dp))
        DashedDivider(color = Color.White.copy(alpha = 0.16f))
        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.weight(1f)) {
                Text(incomeLabel, color = Color.White.copy(alpha = 0.65f), fontSize = 12.sp)
                Spacer(Modifier.height(4.dp))
                Text(
                    if (masked) "¥ ••••" else formatMoney(income),
                    color = Color(0xFF7EE8B0),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(expenseLabel, color = Color.White.copy(alpha = 0.65f), fontSize = 12.sp)
                Spacer(Modifier.height(4.dp))
                Text(
                    if (masked) "¥ ••••" else formatMoney(expense),
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun MonthBillTable(
    year: Int,
    data: AppData,
    currentYm: YearMonth,
    masked: Boolean,
    onOpenMonth: (YearMonth) -> Unit,
) {
    QCard(padding = 16.dp) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("月份", modifier = Modifier.weight(0.65f), color = TextFaintC, fontSize = 11.sp)
            Text("月收入", modifier = Modifier.weight(1.05f), color = TextFaintC, fontSize = 11.sp, textAlign = TextAlign.End)
            Text("月支出", modifier = Modifier.weight(1.05f), color = TextFaintC, fontSize = 11.sp, textAlign = TextAlign.End)
            Text("月结余", modifier = Modifier.weight(1.15f), color = TextFaintC, fontSize = 11.sp, textAlign = TextAlign.End)
            Spacer(Modifier.width(18.dp))
        }
        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(LineC))

        for (m in 12 downTo 1) {
            val ym = YearMonth.of(year, m)
            val inc = data.incomeInMonth(ym)
            val exp = data.expenseInMonth(ym)
            val bal = inc - exp
            val isCurrent = ym == currentYm
            val hasData = inc != 0L || exp != 0L
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isCurrent) PrimaryC.copy(alpha = 0.10f) else Color.Transparent)
                    .clickable { onOpenMonth(ym) }
                    .padding(horizontal = 4.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(0.65f)) {
                    Text(
                        "${m}月",
                        color = if (isCurrent || hasData) TextMainC else TextDimC,
                        fontSize = 13.sp,
                        fontWeight = if (isCurrent || hasData) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }
                BillAmountCell(
                    text = if (masked) "¥ ••••" else formatMoney(inc),
                    color = when {
                        masked -> TextDimC
                        inc == 0L -> TextFaintC
                        else -> GreenC
                    },
                    modifier = Modifier.weight(1.05f),
                )
                BillAmountCell(
                    text = if (masked) "¥ ••••" else formatMoney(exp),
                    color = when {
                        masked -> TextDimC
                        exp == 0L -> TextFaintC
                        else -> TextMainC
                    },
                    modifier = Modifier.weight(1.05f),
                )
                BillAmountCell(
                    text = if (masked) "¥ ••••" else formatMoney(bal),
                    color = when {
                        masked -> TextDimC
                        bal > 0L -> GreenC
                        bal < 0L -> RedC
                        else -> TextFaintC
                    },
                    modifier = Modifier.weight(1.15f),
                )
                Spacer(Modifier.width(2.dp))
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "查看${m}月账单",
                    tint = TextFaintC,
                    modifier = Modifier.size(18.dp),
                )
            }
            if (m > 1) {
                Box(Modifier.fillMaxWidth().padding(horizontal = 4.dp).height(1.dp).background(LineC.copy(alpha = 0.55f)))
            }
        }
    }
}

@Composable
private fun YearBillTable(
    years: List<Int>,
    data: AppData,
    currentYear: Int,
    masked: Boolean,
    onOpenYear: (Int) -> Unit,
) {
    QCard(padding = 16.dp) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("年份", modifier = Modifier.weight(0.75f), color = TextFaintC, fontSize = 11.sp)
            Text("年收入", modifier = Modifier.weight(1.05f), color = TextFaintC, fontSize = 11.sp, textAlign = TextAlign.End)
            Text("年支出", modifier = Modifier.weight(1.05f), color = TextFaintC, fontSize = 11.sp, textAlign = TextAlign.End)
            Text("年结余", modifier = Modifier.weight(1.15f), color = TextFaintC, fontSize = 11.sp, textAlign = TextAlign.End)
            Spacer(Modifier.width(18.dp))
        }
        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(LineC))

        years.forEachIndexed { idx, y ->
            val inc = data.yearIncomeTotal(y)
            val exp = data.yearExpenseTotal(y)
            val bal = inc - exp
            val isCurrent = y == currentYear
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isCurrent) PrimaryC.copy(alpha = 0.10f) else Color.Transparent)
                    .clickable { onOpenYear(y) }
                    .padding(horizontal = 4.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(0.75f)) {
                    Text(
                        "${y}年",
                        color = if (isCurrent || inc != 0L || exp != 0L) TextMainC else TextDimC,
                        fontSize = 13.sp,
                        fontWeight = if (isCurrent || inc != 0L || exp != 0L) FontWeight.SemiBold else FontWeight.Normal,
                    )
                    if (isCurrent) {
                        Text("今年", color = PrimaryC, fontSize = 9.sp, fontWeight = FontWeight.Medium)
                    }
                }
                BillAmountCell(
                    text = if (masked) "¥ ••••" else formatMoney(inc),
                    color = when {
                        masked -> TextDimC
                        inc == 0L -> TextFaintC
                        else -> GreenC
                    },
                    modifier = Modifier.weight(1.05f),
                )
                BillAmountCell(
                    text = if (masked) "¥ ••••" else formatMoney(exp),
                    color = when {
                        masked -> TextDimC
                        exp == 0L -> TextFaintC
                        else -> TextMainC
                    },
                    modifier = Modifier.weight(1.05f),
                )
                BillAmountCell(
                    text = if (masked) "¥ ••••" else formatMoney(bal),
                    color = when {
                        masked -> TextDimC
                        bal > 0L -> GreenC
                        bal < 0L -> RedC
                        else -> TextFaintC
                    },
                    modifier = Modifier.weight(1.15f),
                )
                Spacer(Modifier.width(2.dp))
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "查看${y}年月账单",
                    tint = TextFaintC,
                    modifier = Modifier.size(18.dp),
                )
            }
            if (idx != years.lastIndex) {
                Box(Modifier.fillMaxWidth().padding(horizontal = 4.dp).height(1.dp).background(LineC.copy(alpha = 0.55f)))
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            "年账单为自然年（1.1–12.31）",
            modifier = Modifier.fillMaxWidth(),
            color = TextFaintC,
            fontSize = 11.sp,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun BillAmountCell(text: String, color: Color, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier,
        color = color,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        textAlign = TextAlign.End,
        maxLines = 1,
    )
}