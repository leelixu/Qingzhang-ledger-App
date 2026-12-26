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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingzhang.ledger.AppViewModel
import com.qingzhang.ledger.data.TxnType
import com.qingzhang.ledger.data.localDate
import com.qingzhang.ledger.data.ym
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun CalendarScreen(vm: AppViewModel, onBack: () -> Unit, onOpenTxn: (String) -> Unit) {
    val data by vm.data.collectAsState()
    val today = LocalDate.now()
    var ym by remember { mutableStateOf(YearMonth.now()) }
    var selected by remember { mutableStateOf(today) }

    val monthTxns = data.txns.filter { it.ym() == ym }
    val dayMap = remember(monthTxns) { monthTxns.groupBy { it.localDate() } }
    val monthExpense = monthTxns.filter { it.type == TxnType.EXPENSE }.sumOf { it.amountCents }
    val monthIncome = monthTxns.filter { it.type == TxnType.INCOME }.sumOf { it.amountCents }

    val leading = ym.atDay(1).dayOfWeek.value - 1 // 周一为一周开始
    val cells: List<LocalDate?> = List(leading) { null } + (1..ym.lengthOfMonth()).map { ym.atDay(it) }
    val rows = cells.chunked(7)
    val dayTxns = data.txns.filter { it.localDate() == selected }.sortedByDescending { it.timeMillis }
    val dayExpense = dayTxns.filter { it.type == TxnType.EXPENSE }.sumOf { it.amountCents }
    val dayIncome = dayTxns.filter { it.type == TxnType.INCOME }.sumOf { it.amountCents }

    fun switchMonth(newYm: YearMonth) {
        ym = newYm
        selected = if (newYm == YearMonth.now()) today else newYm.atDay(1)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Bg)
            .background(
                Brush.verticalGradient(
                    0f to GlowNavy.copy(alpha = 0.85f),
                    0.30f to GlowNavy.copy(alpha = 0.28f),
                    0.52f to Bg.copy(alpha = 0f),
                )
            ),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { BackHeader(title = "收支日历", onBack = onBack) }

        // 月份切换
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircleIconButton(
                    icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = "上个月",
                    onClick = { switchMonth(ym.prev()) },
                    size = 40.dp,
                    bg = Color.Transparent,
                )
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("${ym.year}年${ym.monthValue}月", color = TextMainC, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "支出 ${formatMoney(monthExpense)} · 收入 ${formatMoney(monthIncome)}",
                        color = TextDimC,
                        fontSize = 12.sp,
                    )
                }
                CircleIconButton(
                    icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "下个月",
                    onClick = { switchMonth(ym.next()) },
                    size = 40.dp,
                    bg = Color.Transparent,
                )
            }
        }

        // 日历卡
        item {
            QCard(padding = 12.dp) {
                // 星期表头
                Row(modifier = Modifier.fillMaxWidth()) {
                    listOf("一", "二", "三", "四", "五", "六", "日").forEach { w ->
                        Text(
                            w,
                            color = TextFaintC,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                rows.forEach { row ->
                    Row(modifier = Modifier.fillMaxWidth()) {
                        row.forEach { date ->
                            if (date == null) {
                                Spacer(Modifier.weight(1f).height(54.dp))
                            } else {
                                val list = dayMap[date] ?: emptyList()
                                val hasExp = list.any { it.type == TxnType.EXPENSE }
                                val hasInc = list.any { it.type == TxnType.INCOME }
                                val isSel = date == selected
                                val isToday = date == today
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(54.dp)
                                        .padding(2.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (isSel) PrimaryC.copy(alpha = 0.24f) else Color.Transparent)
                                        .then(
                                            if (isSel) Modifier.border(1.dp, PrimaryC.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                                            else Modifier
                                        )
                                        .clickable { selected = date },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            "${date.dayOfMonth}",
                                            color = when {
                                                isSel -> TextMainC
                                                isToday -> PrimaryC
                                                else -> TextMainC.copy(alpha = 0.86f)
                                            },
                                            fontSize = 13.sp,
                                            fontWeight = if (isSel || isToday) FontWeight.Bold else FontWeight.Normal,
                                        )
                                        Spacer(Modifier.height(3.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                            if (hasExp) Box(Modifier.size(4.dp).clip(CircleShape).background(AmberC))
                                            if (hasInc) Box(Modifier.size(4.dp).clip(CircleShape).background(GreenC))
                                        }
                                    }
                                }
                            }
                        }
                        repeat(7 - row.size) { Spacer(Modifier.weight(1f).height(54.dp)) }
                    }
                }
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(6.dp).clip(CircleShape).background(AmberC))
                    Spacer(Modifier.width(4.dp))
                    Text("有支出", color = TextFaintC, fontSize = 11.sp)
                    Spacer(Modifier.width(12.dp))
                    Box(Modifier.size(6.dp).clip(CircleShape).background(GreenC))
                    Spacer(Modifier.width(4.dp))
                    Text("有收入", color = TextFaintC, fontSize = 11.sp)
                    Spacer(Modifier.weight(1f))
                    Text("点日期查看当天流水", color = TextFaintC, fontSize = 11.sp)
                }
            }
        }

        // 选中日期的流水
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)) {
                Text(
                    "${selected.monthValue}月${selected.dayOfMonth}日 ${weekName(selected)}" + if (selected == today) " · 今天" else "",
                    color = TextMainC,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                val parts = mutableListOf<String>()
                if (dayExpense > 0) parts += "支 ${formatMoney(dayExpense)}"
                if (dayIncome > 0) parts += "收 ${formatMoney(dayIncome)}"
                if (parts.isNotEmpty()) Text(parts.joinToString(" · "), color = TextDimC, fontSize = 12.sp)
            }
        }
        if (dayTxns.isEmpty()) {
            item {
                QCard(padding = 8.dp) { EmptyHint("这一天没有记账") }
            }
        } else {
            item {
                QCard(padding = 14.dp) {
                    dayTxns.forEachIndexed { index, txn ->
                        TxnRow(txn = txn, data = data, onClick = { onOpenTxn(txn.id) })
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