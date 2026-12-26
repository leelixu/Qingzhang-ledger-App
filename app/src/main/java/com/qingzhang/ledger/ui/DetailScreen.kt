package com.qingzhang.ledger.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingzhang.ledger.AppViewModel
import com.qingzhang.ledger.data.TxnType
import com.qingzhang.ledger.data.accountName
import com.qingzhang.ledger.data.categoryColor
import com.qingzhang.ledger.data.categoryEmoji
import com.qingzhang.ledger.data.categoryName

@Composable
fun DetailScreen(vm: AppViewModel, txnId: String, onBack: () -> Unit, onEdit: () -> Unit) {
    val data by vm.data.collectAsState()
    val txn = data.txns.firstOrNull { it.id == txnId }
    var confirmDelete by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Bg)
            .background(
                Brush.verticalGradient(
                    0f to GlowIndigo.copy(alpha = 0.55f),
                    0.30f to Bg.copy(alpha = 0f),
                )
            )
            .padding(horizontal = 16.dp),
    ) {
        BackHeader(
            title = "流水详情",
            onBack = onBack,
        )

        if (txn == null) {
            EmptyHint("这条记录不存在或已被删除")
            return@Column
        }

        val isTransfer = txn.type == TxnType.TRANSFER
        val emoji = if (isTransfer) "🔁" else data.categoryEmoji(txn.categoryId)
        val color = if (isTransfer) 0xFF38BDF8L else data.categoryColor(txn.categoryId)
        val title = if (isTransfer) {
            "${data.accountName(txn.accountId)} → ${data.accountName(txn.toAccountId)}"
        } else {
            data.categoryName(txn.categoryId)
        }
        val (amountText, amountColor) = when (txn.type) {
            TxnType.EXPENSE -> "-" + formatMoney(txn.amountCents) to TextMainC
            TxnType.INCOME -> "+" + formatMoney(txn.amountCents) to GreenC
            TxnType.TRANSFER -> formatMoney(txn.amountCents) to Color(0xFF7DD3FC)
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Spacer(Modifier.height(4.dp))
            QCard(padding = 20.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    EmojiBadge(emoji, color, 52.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(title, color = TextMainC, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            when (txn.type) {
                                TxnType.EXPENSE -> "支出"
                                TxnType.INCOME -> "收入"
                                TxnType.TRANSFER -> "账户转账"
                            },
                            color = TextDimC,
                            fontSize = 12.sp,
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text(amountText, color = amountColor, fontSize = 34.sp, fontWeight = FontWeight.Bold)
            }

            // 具体明细只保留备注：不显示时间、支付账户 / 转入账户、分类与标签；没有备注时留空
            QCard(padding = 14.dp) {
                InfoRow(
                    "备注",
                    txn.note,
                    if (txn.note.isBlank()) TextFaintC else TextMainC,
                )
            }

            // 编辑按钮放大并移到删除上方，两个按钮紧挨着纵向排列
            QButton(
                text = "编辑",
                onClick = onEdit,
                modifier = Modifier.fillMaxWidth(),
                bg = PrimaryC,
                fg = OnPrimaryC,
                height = 56.dp,
                fontSize = 17.sp,
            )
            QButton(
                text = "删除这条记录",
                onClick = { confirmDelete = true },
                modifier = Modifier.fillMaxWidth(),
                bg = SurfaceC,
                fg = RedC,
                height = 52.dp,
                fontSize = 16.sp,
            )
            Spacer(Modifier.height(12.dp))
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = SurfaceC,
            title = { Text("删除这条记录？", color = TextMainC, fontSize = 17.sp, fontWeight = FontWeight.SemiBold) },
            text = { Text("删除后会移入回收站，${AppViewModel.TRASH_DAYS} 天内可在「设置 → 回收站」恢复，相关账户余额也会同步变化。", color = TextDimC, fontSize = 14.sp) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    vm.deleteTxn(txnId)
                    onBack()
                }) { Text("删除", color = RedC, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("取消", color = TextDimC) }
            },
        )
    }
}