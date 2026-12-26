package com.qingzhang.ledger.ui

import android.widget.Toast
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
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
import com.qingzhang.ledger.data.Txn
import com.qingzhang.ledger.data.TxnType
import com.qingzhang.ledger.data.categoryName
import com.qingzhang.ledger.data.localDate
import com.qingzhang.ledger.data.ym
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun BillsScreen(
    vm: AppViewModel,
    onOpenTxn: (String) -> Unit,
    onSearch: () -> Unit = {},
    onCalendar: () -> Unit = {},
    onEdit: (String) -> Unit = {},
    bottomInset: Dp = 0.dp,
) {
    val data by vm.data.collectAsState()
    val ctx = LocalContext.current
    var ym by remember { mutableStateOf(YearMonth.now()) }
    var actionTxn by remember { mutableStateOf<Txn?>(null) }
    var deleteTarget by remember { mutableStateOf<Txn?>(null) }
    val monthTxns = data.txns.filter { it.ym() == ym }
    val expense = monthTxns.filter { it.type == TxnType.EXPENSE }.sumOf { it.amountCents }
    val income = monthTxns.filter { it.type == TxnType.INCOME }.sumOf { it.amountCents }
    val grouped = monthTxns.sortedByDescending { it.timeMillis }.groupBy { it.localDate() }
    val sortedDates = grouped.keys.sortedDescending()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Bg)
            .background(
                Brush.verticalGradient(
                    0f to GlowNavy.copy(alpha = 0.85f),
                    0.28f to GlowNavy.copy(alpha = 0.30f),
                    0.50f to Bg.copy(alpha = 0f),
                )
            ),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 20.dp + bottomInset),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            PageTitle(
                title = "流水",
                trailing = {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircleIconButton(
                            icon = Icons.Outlined.Search,
                            contentDescription = "搜索",
                            onClick = onSearch,
                            size = 44.dp,
                        )
                        CircleIconButton(
                            icon = Icons.Outlined.CalendarMonth,
                            contentDescription = "收支日历",
                            onClick = onCalendar,
                            size = 44.dp,
                        )
                    }
                },
            )
        }

        // 月份切换
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircleIconButton(
                    icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = "上个月",
                    onClick = { ym = ym.prev() },
                    size = 40.dp,
                    bg = Color.Transparent,
                )
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("${ym.monthValue}月", color = TextMainC, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text("${ym.year}年 · ${monthTxns.size} 笔", color = TextDimC, fontSize = 12.sp)
                }
                CircleIconButton(
                    icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "下个月",
                    onClick = { ym = ym.next() },
                    size = 40.dp,
                    bg = Color.Transparent,
                )
            }
        }

        // 汇总卡
        item {
            QCard(padding = 20.dp) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${ym.monthValue}月支出", color = TextDimC, fontSize = 13.sp)
                        Spacer(Modifier.height(4.dp))
                        SplitAmount(cents = expense, color = TextMainC, intSize = 30.sp)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("收入 +${formatMoney(income)}", color = GreenC, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(4.dp))
                        Text("结余 ${formatMoney(income - expense)}", color = TextDimC, fontSize = 13.sp)
                    }
                }
            }
        }

        if (sortedDates.isEmpty()) {
            item {
                QCard(padding = 8.dp) { EmptyHint("这个月还没有流水，点底部「记一笔」记一笔") }
            }
        }

        sortedDates.forEach { date ->
            val list = grouped[date] ?: emptyList()
            val dayExpense = list.filter { it.type == TxnType.EXPENSE }.sumOf { it.amountCents }
            val dayIncome = list.filter { it.type == TxnType.INCOME }.sumOf { it.amountCents }
            item(key = "h_$date") {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "${date.monthValue}月${date.dayOfMonth}日",
                            color = TextMainC,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.padding(horizontal = 4.dp))
                        Text(
                            weekShort(date) + if (date == LocalDate.now()) " · 今天" else "",
                            color = TextDimC,
                            fontSize = 12.sp,
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    val parts = mutableListOf<String>()
                    if (dayExpense > 0) parts += "支 ${formatMoney(dayExpense)}"
                    if (dayIncome > 0) parts += "收 ${formatMoney(dayIncome)}"
                    if (parts.isNotEmpty()) Text(parts.joinToString(" · "), color = TextDimC, fontSize = 12.sp)
                }
            }
            item(key = "c_$date") {
                QCard(padding = 14.dp) {
                    list.forEachIndexed { index, txn ->
                        TxnRow(
                            txn = txn,
                            data = data,
                            onClick = { onOpenTxn(txn.id) },
                            onLongClick = { actionTxn = txn },
                        )
                        if (index != list.lastIndex) {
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

        if (sortedDates.isNotEmpty()) {
            item {
                Text(
                    "长按任意一条流水可快速修改或删除",
                    color = TextFaintC,
                    fontSize = 12.sp,
                    modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                )
            }
        }
    }

    // 长按菜单：查看明细 / 修改 / 删除
    actionTxn?.let { txn ->
        AlertDialog(
            onDismissRequest = { actionTxn = null },
            containerColor = SurfaceC,
            title = {
                Text(
                    "这条${if (txn.type == TxnType.TRANSFER) "转账" else data.categoryName(txn.categoryId)} · ${formatMoney(txn.amountCents)}",
                    color = TextMainC,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    DialogAction("查看明细") {
                        actionTxn = null
                        onOpenTxn(txn.id)
                    }
                    DialogAction("修改") {
                        actionTxn = null
                        onEdit(txn.id)
                    }
                    DialogAction("删除", color = RedC) {
                        actionTxn = null
                        deleteTarget = txn
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { actionTxn = null }) { Text("取消", color = TextDimC) }
            },
        )
    }

    deleteTarget?.let { txn ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = SurfaceC,
            title = { Text("删除这条记录？", color = TextMainC, fontSize = 17.sp, fontWeight = FontWeight.SemiBold) },
            text = {
                Text(
                    "删除后会移入回收站，${AppViewModel.TRASH_DAYS} 天内可在「设置 → 回收站」恢复。",
                    color = TextDimC,
                    fontSize = 14.sp,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    deleteTarget = null
                    vm.deleteTxn(txn.id)
                    Toast.makeText(ctx, "已移入回收站", Toast.LENGTH_SHORT).show()
                }) { Text("删除", color = RedC, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("取消", color = TextDimC) }
            },
        )
    }
}

@Composable
private fun DialogAction(text: String, color: Color = TextMainC, onClick: () -> Unit) {
    Text(
        text,
        color = color,
        fontSize = 16.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 11.dp),
    )
}

private fun weekShort(date: LocalDate): String = when (date.dayOfWeek.value) {
    1 -> "周一"; 2 -> "周二"; 3 -> "周三"; 4 -> "周四"; 5 -> "周五"; 6 -> "周六"; else -> "周日"
}