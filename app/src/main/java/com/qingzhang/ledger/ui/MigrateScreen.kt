package com.qingzhang.ledger.ui

import android.widget.Toast
import androidx.compose.foundation.background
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingzhang.ledger.AppViewModel
import com.qingzhang.ledger.data.Category
import com.qingzhang.ledger.data.TxnType

@Composable
fun MigrateScreen(vm: AppViewModel, onBack: () -> Unit) {
    val data by vm.data.collectAsState()
    val ctx = LocalContext.current
    var tab by remember { mutableStateOf(TxnType.EXPENSE) }
    var fromId by remember { mutableStateOf<String?>(null) }
    var toId by remember { mutableStateOf<String?>(null) }
    var pickDialog by remember { mutableStateOf(0) } // 0 无 / 1 源分类 / 2 目标分类
    var confirm by remember { mutableStateOf(false) }

    val categories = data.categories.filter { it.type == tab }
    val fromCat = categories.firstOrNull { it.id == fromId }
    val toCat = categories.firstOrNull { it.id == toId }
    val affected = data.txns.count { it.categoryId == fromId && fromId != null }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Bg)
            .background(
                Brush.verticalGradient(
                    0f to GlowIndigo.copy(alpha = 0.55f),
                    0.28f to Bg.copy(alpha = 0f),
                )
            )
            .padding(horizontal = 16.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            BackHeader(title = "数据迁移", onBack = onBack)

            Text(
                "把某个分类下的全部流水，一次性迁移到另一个同类型分类。适合整理分类（例如把「零食」并入「餐饮」）。",
                color = TextDimC,
                fontSize = 13.sp,
                modifier = Modifier.padding(horizontal = 4.dp),
            )

            PillTabs(
                options = listOf(TxnType.EXPENSE to "支出分类", TxnType.INCOME to "收入分类"),
                selected = tab,
                onSelect = {
                    if (it != tab) {
                        tab = it
                        fromId = null
                        toId = null
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )

            if (categories.size < 2) {
                QCard(padding = 8.dp) { EmptyHint("至少需要 2 个分类才能迁移") }
            } else {
                QCard(padding = 14.dp) {
                    SelectorRow("源分类", fromCat?.let { "${it.emoji} ${it.name}" } ?: "请选择要迁出的分类", fromCat != null) { pickDialog = 1 }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(LineC))
                    SelectorRow("目标分类", toCat?.let { "${it.emoji} ${it.name}" } ?: "请选择迁入的分类", toCat != null) { pickDialog = 2 }
                }

                QCard(padding = 16.dp) {
                    if (fromCat == null || toCat == null) {
                        Text("请先选择源分类和目标分类", color = TextDimC, fontSize = 13.sp)
                    } else {
                        Text(
                            "将「${fromCat.name}」下的 $affected 笔流水迁移到「${toCat.name}」",
                            color = TextMainC,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text("迁移后分类本身不会删除，原分类下不再有流水；此操作不能一键撤销。", color = TextFaintC, fontSize = 12.sp)
                    }
                }

                QButton(
                    text = if (affected > 0) "开始迁移（$affected 笔）" else "开始迁移",
                    onClick = { confirm = true },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = fromCat != null && toCat != null && fromCat.id != toCat.id && affected > 0,
                )
            }
            Spacer(Modifier.height(8.dp))
        }
    }

    if (pickDialog != 0) {
        val pickingFrom = pickDialog == 1
        AlertDialog(
            onDismissRequest = { pickDialog = 0 },
            containerColor = SurfaceC,
            title = {
                Text(
                    if (pickingFrom) "选择源分类" else "选择目标分类",
                    color = TextMainC,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            },
            text = {
                Column {
                    categories.forEach { c: Category ->
                        val count = data.txns.count { it.categoryId == c.id }
                        val disabled = !pickingFrom && c.id == fromId
                        val selected = if (pickingFrom) c.id == fromId else c.id == toId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(enabled = !disabled) {
                                    if (pickingFrom) {
                                        fromId = c.id
                                        if (toId == c.id) toId = null
                                    } else {
                                        toId = c.id
                                    }
                                    pickDialog = 0
                                }
                                .padding(vertical = 9.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            EmojiBadge(c.emoji, c.colorArgb, 36.dp)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    c.name,
                                    color = if (disabled) TextFaintC else TextMainC,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(if (disabled) "源分类已选" else "$count 笔流水", color = TextFaintC, fontSize = 12.sp)
                            }
                            if (selected) Text("✓", color = PrimaryC, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { pickDialog = 0 }) { Text("取消", color = TextDimC) }
            },
        )
    }

    if (confirm && fromCat != null && toCat != null) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            containerColor = SurfaceC,
            title = { Text("确认迁移？", color = TextMainC, fontSize = 17.sp, fontWeight = FontWeight.SemiBold) },
            text = {
                Text(
                    "即将把「${fromCat.name}」下的 $affected 笔流水全部改为「${toCat.name}」，迁移后无法一键撤销。",
                    color = TextDimC,
                    fontSize = 14.sp,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirm = false
                    val n = vm.migrateCategory(fromCat.id, toCat.id)
                    Toast.makeText(ctx, "已迁移 $n 笔流水到「${toCat.name}」", Toast.LENGTH_LONG).show()
                    fromId = null
                    toId = null
                }) { Text("迁移", color = PrimaryC, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { confirm = false }) { Text("取消", color = TextDimC) }
            },
        )
    }
}

@Composable
private fun SelectorRow(label: String, value: String, chosen: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = TextDimC, fontSize = 14.sp, modifier = Modifier.width(76.dp))
        Text(
            value,
            color = if (chosen) TextMainC else TextFaintC,
            fontSize = 15.sp,
            fontWeight = if (chosen) FontWeight.SemiBold else FontWeight.Normal,
            modifier = Modifier.weight(1f),
        )
        Text("›", color = TextFaintC, fontSize = 20.sp)
    }
}