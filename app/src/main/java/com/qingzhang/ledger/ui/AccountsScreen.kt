package com.qingzhang.ledger.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingzhang.ledger.AppViewModel
import com.qingzhang.ledger.data.Account
import com.qingzhang.ledger.data.SeedData
import com.qingzhang.ledger.data.accountBalance
import com.qingzhang.ledger.data.netWorthCents
import com.qingzhang.ledger.data.newId
import com.qingzhang.ledger.data.totalAssetsCents
import com.qingzhang.ledger.data.totalLiabilitiesCents

fun accountKindEmoji(kind: String): String = when (kind) {
    "现金" -> "💵"
    "钱包" -> "📱"
    "储蓄卡" -> "🏦"
    "信用卡" -> "💳"
    "负债" -> "💳"
    else -> "💰"
}

/** 资产管家分组：现金 / 储蓄卡 / 虚拟账户 / 负债 / 其他 */
private val ACCOUNT_GROUP_ORDER = listOf("现金", "储蓄卡", "虚拟账户", "负债", "其他")

private fun accountGroupLabel(kind: String): String = when (kind) {
    "现金" -> "现金"
    "储蓄卡" -> "储蓄卡"
    "钱包" -> "虚拟账户"
    "信用卡", "负债" -> "负债"
    else -> "其他"
}

@Composable
fun AccountsScreen(vm: AppViewModel, onBack: () -> Unit) {
    val data by vm.data.collectAsState()
    var dialogOpen by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Account?>(null) }

    val totalAssets = data.totalAssetsCents()
    val totalLiabilities = data.totalLiabilitiesCents()
    val netWorth = data.netWorthCents()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Bg)
            .background(
                Brush.verticalGradient(
                    0f to GlowNavy.copy(alpha = 0.70f),
                    0.30f to Bg.copy(alpha = 0f),
                )
            )
            .padding(horizontal = 16.dp),
    ) {
        BackHeader(
            title = "资产管家",
            onBack = onBack,
            trailing = {
                Text(
                    "＋ 添加",
                    color = PrimaryC,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { editing = null; dialogOpen = true }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                )
            },
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // 资产总览卡：净资产（大号）+ 全部资产 / 负债
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(HeroAC, HeroBC, HeroCC)
                        )
                    )
                    .border(1.dp, TextMainC.copy(alpha = 0.10f), RoundedCornerShape(24.dp))
                    .padding(18.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("净资产", color = TextDimC, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(TextMainC.copy(alpha = 0.07f))
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Text("${data.accounts.size} 个账户", color = TextDimC, fontSize = 12.sp)
                    }
                }
                Spacer(Modifier.height(6.dp))
                if (data.hideAmounts) {
                    MaskedAmount(intSize = 32.sp)
                } else {
                    SplitAmount(
                        cents = netWorth,
                        color = if (netWorth < 0) RedC else TextMainC,
                        intSize = 32.sp,
                    )
                }
                Spacer(Modifier.height(14.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(TextMainC.copy(alpha = 0.10f))
                )
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("全部资产", color = TextDimC, fontSize = 12.sp)
                        Spacer(Modifier.height(4.dp))
                        if (data.hideAmounts) {
                            MaskedAmount(intSize = 20.sp)
                        } else {
                            SplitAmount(
                                cents = totalAssets,
                                color = if (totalAssets < 0) RedC else TextMainC,
                                intSize = 20.sp,
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                        Text("负债", color = TextDimC, fontSize = 12.sp)
                        Spacer(Modifier.height(4.dp))
                        if (data.hideAmounts) {
                            MaskedAmount(intSize = 20.sp)
                        } else {
                            SplitAmount(
                                cents = totalLiabilities,
                                color = if (totalLiabilities > 0) RedC else TextMainC,
                                intSize = 20.sp,
                            )
                        }
                    }
                }
            }

            // 资产趋势折线图：近 6 / 12 个月每月末全部资产、净资产、负债
            AssetsTrendCard(data = data)

            // 按账户类型分组展示
            val grouped = data.accounts.groupBy { accountGroupLabel(it.kind) }
            ACCOUNT_GROUP_ORDER.forEach { label ->
                val accs = grouped[label].orEmpty()
                if (accs.isNotEmpty()) {
                    val groupTotal = accs.sumOf { data.accountBalance(it.id) }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 4.dp, end = 4.dp, top = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(label, color = TextMainC, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.width(6.dp))
                        Text("${accs.size}", color = TextFaintC, fontSize = 12.sp)
                        Spacer(Modifier.weight(1f))
                        if (data.hideAmounts) {
                            Text("¥ ••••", color = TextFaintC, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        } else {
                            Text(
                                formatMoney(groupTotal),
                                color = if (groupTotal < 0) RedC else TextDimC,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                    QCard(padding = 6.dp) {
                        accs.forEachIndexed { index, acc ->
                            val balance = data.accountBalance(acc.id)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { editing = acc; dialogOpen = true }
                                    .padding(horizontal = 8.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                EmojiBadge(accountKindEmoji(acc.kind), acc.colorArgb, 42.dp)
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        acc.name,
                                        color = TextMainC,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(acc.kind, color = TextFaintC, fontSize = 12.sp)
                                }
                                if (data.hideAmounts) {
                                    Text("¥ ••••", color = TextFaintC, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                } else {
                                    Text(
                                        formatMoney(balance),
                                        color = if (balance < 0) RedC else TextMainC,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                            if (index != accs.lastIndex) {
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp)
                                        .height(1.dp)
                                        .background(LineC)
                                )
                            }
                        }
                    }
                }
            }

            if (data.accounts.isEmpty()) {
                EmptyHint("还没有账户，点右上角添加")
            }

            Text(
                "点击账户可修改或删除。信用卡 / 负债类账户计入「负债」，其余账户计入「全部资产」；删除账户会同时删除它的全部流水。",
                color = TextFaintC,
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 4.dp, bottom = 24.dp),
            )
        }
    }

    if (dialogOpen) {
        AccountEditDialog(
            initial = editing,
            defaultColor = SeedData.colors[data.accounts.size % SeedData.colors.size],
            onDismiss = { dialogOpen = false },
            onSave = { acc ->
                if (editing == null) vm.addAccount(acc) else vm.updateAccount(acc)
                dialogOpen = false
            },
            onDelete = editing?.let { acc ->
                {
                    vm.deleteAccount(acc.id)
                    dialogOpen = false
                }
            },
        )
    }
}

@Composable
private fun AccountEditDialog(
    initial: Account?,
    defaultColor: Long,
    onDismiss: () -> Unit,
    onSave: (Account) -> Unit,
    onDelete: (() -> Unit)?,
) {
    val ctx = LocalContext.current
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var kind by remember { mutableStateOf(initial?.kind ?: "现金") }
    var initialText by remember {
        mutableStateOf(if (initial != null && initial.initialCents != 0L) formatYuanPlain(initial.initialCents) else "")
    }
    var color by remember { mutableStateOf(initial?.colorArgb ?: defaultColor) }
    var confirmDelete by remember { mutableStateOf(false) }
    val kinds = listOf("现金", "储蓄卡", "钱包", "信用卡", "负债", "其他")

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceC,
        title = {
            Text(
                if (initial == null) "添加账户" else "编辑账户",
                color = TextMainC,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                QTextField(value = name, onValueChange = { name = it.take(12) }, placeholder = "账户名称")
                Text("类型（信用卡 / 负债计入负债）", color = TextDimC, fontSize = 12.sp)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    kinds.chunked(3).forEach { rowKinds ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            rowKinds.forEach { k ->
                                val sel = k == kind
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (sel) PrimaryC else Surface2C)
                                        .clickable { kind = k }
                                        .padding(horizontal = 12.dp, vertical = 7.dp),
                                ) {
                                    Text(k, color = if (sel) Color.White else TextDimC, fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }
                QTextField(
                    value = initialText,
                    onValueChange = { initialText = it },
                    placeholder = "初始余额（元，可为负）",
                    keyboardType = KeyboardType.Decimal,
                )
                Text("颜色", color = TextDimC, fontSize = 12.sp)
                ColorPicker(selected = color, onSelect = { color = it }, colors = SeedData.colors)
                if (onDelete != null && !confirmDelete) {
                    Text(
                        "删除这个账户",
                        color = RedC,
                        fontSize = 13.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { confirmDelete = true }
                            .padding(vertical = 4.dp),
                    )
                }
                if (onDelete != null && confirmDelete) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(RedC.copy(alpha = 0.12f))
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("确认删除？关联流水也会删除", color = RedC, fontSize = 12.sp, modifier = Modifier.weight(1f))
                        Text(
                            "确认",
                            color = RedC,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { onDelete?.invoke() }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                        Text(
                            "取消",
                            color = TextDimC,
                            fontSize = 13.sp,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { confirmDelete = false }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val n = name.trim()
                if (n.isEmpty()) {
                    Toast.makeText(ctx, "请输入账户名称", Toast.LENGTH_SHORT).show()
                } else {
                    val cents = if (initialText.isBlank()) 0L else parseYuanToCents(initialText)
                    if (cents == null) {
                        Toast.makeText(ctx, "初始余额格式不正确", Toast.LENGTH_SHORT).show()
                    } else {
                        onSave(
                            Account(
                                id = initial?.id ?: newId(),
                                name = n,
                                kind = kind,
                                initialCents = cents,
                                colorArgb = color,
                            )
                        )
                    }
                }
            }) { Text("保存", color = PrimaryC, fontWeight = FontWeight.SemiBold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消", color = TextDimC) }
        },
    )
}