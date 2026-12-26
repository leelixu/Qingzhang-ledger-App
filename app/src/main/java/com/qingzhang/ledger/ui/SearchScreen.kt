package com.qingzhang.ledger.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingzhang.ledger.AppViewModel
import com.qingzhang.ledger.data.TxnType
import com.qingzhang.ledger.data.accountName
import com.qingzhang.ledger.data.categoryName
import com.qingzhang.ledger.data.localDate

@Composable
fun SearchScreen(vm: AppViewModel, onBack: () -> Unit, onOpenTxn: (String) -> Unit) {
    val data by vm.data.collectAsState()
    var query by remember { mutableStateOf("") }
    val q = query.trim().lowercase()

    val results = remember(q, data) {
        if (q.isEmpty()) emptyList()
        else data.txns.filter { t ->
            val hay = listOf(
                data.categoryName(t.categoryId),
                t.note,
                t.tags.joinToString(" "),
                data.accountName(t.accountId),
                t.toAccountId?.let { data.accountName(it) } ?: "",
                formatYuanPlain(t.amountCents),
                formatMoney(t.amountCents),
                t.amountCents.toString(),
            ).joinToString(" ").lowercase()
            hay.contains(q)
        }.sortedByDescending { it.timeMillis }
    }
    val grouped = results.groupBy { it.localDate() }
    val dates = grouped.keys.sortedDescending()
    val resExpense = results.filter { it.type == TxnType.EXPENSE }.sumOf { it.amountCents }
    val resIncome = results.filter { it.type == TxnType.INCOME }.sumOf { it.amountCents }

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
        item { BackHeader(title = "搜索", onBack = onBack) }

        item {
            QTextField(
                value = query,
                onValueChange = { query = it.take(30) },
                placeholder = "搜索类别 / 备注 / 标签 / 金额",
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (q.isEmpty()) {
            item {
                QCard(padding = 8.dp) {
                    EmptyHint("输入关键词，搜索全部月份的流水\n支持类别名、备注、#标签、账户名和金额")
                }
            }
        } else if (results.isEmpty()) {
            item {
                QCard(padding = 8.dp) {
                    EmptyHint("没有找到与「${query.trim()}」相关的流水")
                }
            }
        } else {
            item {
                Text(
                    "找到 ${results.size} 笔 · 收入 ${formatMoney(resIncome)} · 支出 ${formatMoney(resExpense)}",
                    color = TextDimC,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
            dates.forEach { date ->
                val list = grouped[date] ?: emptyList()
                item(key = "sh_$date") {
                    Text(
                        dayLabelWithYear(date) + " " + weekName(date),
                        color = TextDimC,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(start = 4.dp, top = 2.dp),
                    )
                }
                item(key = "sc_$date") {
                    QCard(padding = 14.dp) {
                        list.forEachIndexed { index, txn ->
                            TxnRow(txn = txn, data = data, onClick = { onOpenTxn(txn.id) })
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
        }
    }
}