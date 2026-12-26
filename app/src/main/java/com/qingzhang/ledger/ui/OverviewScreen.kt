package com.qingzhang.ledger.ui

import android.widget.Toast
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingzhang.ledger.AppViewModel
import com.qingzhang.ledger.data.TxnType
import com.qingzhang.ledger.data.expenseInMonth
import com.qingzhang.ledger.data.incomeInMonth
import com.qingzhang.ledger.data.localDate
import com.qingzhang.ledger.data.txnsInMonth
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun OverviewScreen(
    vm: AppViewModel,
    onOpenTxn: (String) -> Unit,
    onBill: () -> Unit,
    onSettings: () -> Unit,
    bottomInset: Dp = 0.dp,
    onStartBookkeeping: () -> Unit = {},
) {
    val data by vm.data.collectAsState()
    val ctx = LocalContext.current
    var showClearDemoDialog by remember { mutableStateOf(false) }
    val today = LocalDate.now()
    val ym = YearMonth.now()
    val monthTxns = data.txnsInMonth(ym)
    val monthExpense = data.expenseInMonth(ym)
    val monthIncome = data.incomeInMonth(ym)
    val todayTxns = data.txns.filter { it.localDate() == today }.sortedByDescending { it.timeMillis }
    val budget = data.monthlyBudgetCents
    // 过去 7 天：不含今天，昨天起往前推 7 个自然日
    val pastDays = (1..7).map { today.minusDays(it.toLong()) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Bg)
            .background(
                Brush.verticalGradient(
                    0f to GlowWarm.copy(alpha = 0.85f),
                    0.25f to GlowWarm.copy(alpha = 0.30f),
                    0.45f to Bg.copy(alpha = 0f),
                )
            ),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 顶部固定头部：年月 + 本月收入 / 支出（不随流水滚动）
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onBill)
                    .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(0.85f)) {
                    Text("${ym.year}年", color = TextDimC, fontSize = 12.sp)
                    Spacer(Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "${ym.monthValue}月",
                            color = TextMainC,
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 34.sp,
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("›", color = TextFaintC, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("收入", color = TextDimC, fontSize = 12.sp)
                    Spacer(Modifier.height(4.dp))
                    if (data.hideAmounts) {
                        MaskedAmount(intSize = 20.sp, color = GreenC)
                    } else {
                        SplitAmount(cents = monthIncome, color = GreenC, prefix = "+", intSize = 20.sp)
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.End,
                ) {
                    Text("支出", color = TextDimC, fontSize = 12.sp)
                    Spacer(Modifier.height(4.dp))
                    if (data.hideAmounts) {
                        MaskedAmount(intSize = 20.sp, color = TextMainC)
                    } else {
                        SplitAmount(cents = monthExpense, color = TextMainC, intSize = 20.sp)
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(LineC.copy(alpha = 0.7f)),
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 20.dp + bottomInset),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // 示例账本提示条：首次启动展示虚构数据，确认图表效果后可一键清空开始记账
                if (data.isDemo) {
                    item(key = "demo-banner") {
                        DemoBanner(onClick = { showClearDemoDialog = true })
                    }
                }

                // 预算横幅
                item {
                    if (budget > 0L) {
                        BudgetBanner(spentCents = monthExpense, budgetCents = budget)
                    } else {
                        QCard(onClick = onSettings, padding = 16.dp, radius = 20.dp, bg = Surface2C) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("还没有设置本月预算", color = TextDimC, fontSize = 14.sp, modifier = Modifier.weight(1f))
                                Text("去设置 ›", color = PrimaryC, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                // 今日流水：全部直接展示
                item {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                        Text("今日流水", color = TextMainC, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.weight(1f))
                        if (todayTxns.isNotEmpty()) {
                            Text("${todayTxns.size} 笔", color = TextFaintC, fontSize = 13.sp)
                        }
                    }
                }
                if (todayTxns.isEmpty()) {
                    item {
                        QCard(padding = 12.dp) {
                            EmptyHint("今天还没有记账，点底部按钮记一笔")
                        }
                    }
                } else {
                    item {
                        QCard(padding = 14.dp) {
                            todayTxns.forEachIndexed { index, txn ->
                                TxnRow(txn = txn, data = data, onClick = { onOpenTxn(txn.id) }, maskAmount = data.hideAmounts)
                                if (index != todayTxns.lastIndex) {
                                    Box(
                                        Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 4.dp)
                                            .height(1.dp)
                                            .background(LineC),
                                    )
                                }
                            }
                        }
                    }
                }

                // 过去 7 天：每天一个日期分组，当天流水全部直接展示
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 6.dp),
                    ) {
                        Text("过去 7 天", color = TextMainC, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.weight(1f))
                        val rangeStart = pastDays.last()
                        val rangeEnd = pastDays.first()
                        val rangeText = if (rangeStart.year == rangeEnd.year) {
                            "${rangeStart.monthValue}月${rangeStart.dayOfMonth}日 – ${rangeEnd.monthValue}月${rangeEnd.dayOfMonth}日"
                        } else {
                            "${rangeStart.year}年${rangeStart.monthValue}月${rangeStart.dayOfMonth}日 – ${rangeEnd.monthValue}月${rangeEnd.dayOfMonth}日"
                        }
                        Text(rangeText, color = TextFaintC, fontSize = 12.sp)
                    }
                }
                pastDays.forEach { day ->
                    val dayTxns = data.txns.filter { it.localDate() == day }.sortedByDescending { it.timeMillis }
                    item(key = "past-day-$day") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    pastDayTitle(day, today),
                                    color = TextMainC,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Spacer(Modifier.weight(1f))
                                if (dayTxns.isNotEmpty()) {
                                    Text("${dayTxns.size} 笔", color = TextFaintC, fontSize = 12.sp)
                                }
                            }
                            if (dayTxns.isEmpty()) {
                                QCard(padding = 14.dp) {
                                    Text("这一天没有记账", color = TextFaintC, fontSize = 13.sp)
                                }
                            } else {
                                QCard(padding = 14.dp) {
                                    dayTxns.forEachIndexed { index, txn ->
                                        TxnRow(txn = txn, data = data, onClick = { onOpenTxn(txn.id) }, maskAmount = data.hideAmounts)
                                        if (index != dayTxns.lastIndex) {
                                            Box(
                                                Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 4.dp)
                                                    .height(1.dp)
                                                    .background(LineC),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showClearDemoDialog) {
        AlertDialog(
            onDismissRequest = { showClearDemoDialog = false },
            containerColor = SurfaceC,
            title = {
                Text("清空示例账本？", color = TextMainC, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            },
            text = {
                Text(
                    "将删除示例账本里的全部虚构流水、账户、分类和预算设置，恢复为空白轻账，之后就可以开始记自己的账了。",
                    color = TextDimC,
                    fontSize = 14.sp,
                    lineHeight = 21.sp,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearDemoDialog = false
                        vm.clearDemoLedger()
                        Toast.makeText(ctx, "示例账本已清空，开始记账吧", Toast.LENGTH_SHORT).show()
                        onStartBookkeeping()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryC, contentColor = OnPrimaryC),
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 0.dp),
                    modifier = Modifier.height(38.dp),
                ) {
                    Text("清空并开始记账", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDemoDialog = false }) {
                    Text("取消", color = TextDimC)
                }
            },
        )
    }
}

@Composable
private fun DemoBanner(onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.horizontalGradient(
                    listOf(PrimaryC.copy(alpha = 0.18f), Surface2C)
                )
            )
            .border(1.dp, PrimaryC.copy(alpha = 0.42f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("✨", fontSize = 14.sp)
        Spacer(Modifier.width(7.dp))
        Text(
            "当前是示例账本（虚构数据）",
            color = TextMainC,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            "清空并开始记账 ›",
            color = PrimaryC,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

private fun pastDayTitle(day: LocalDate, today: LocalDate): String {
    val datePart = if (day.year == today.year) {
        "${day.monthValue}月${day.dayOfMonth}日 ${weekName(day)}"
    } else {
        "${day.year}年${day.monthValue}月${day.dayOfMonth}日 ${weekName(day)}"
    }
    return if (day == today.minusDays(1)) "昨天 · $datePart" else datePart
}

fun weekName(date: LocalDate): String = when (date.dayOfWeek.value) {
    1 -> "周一"; 2 -> "周二"; 3 -> "周三"; 4 -> "周四"; 5 -> "周五"; 6 -> "周六"; else -> "周日"
}