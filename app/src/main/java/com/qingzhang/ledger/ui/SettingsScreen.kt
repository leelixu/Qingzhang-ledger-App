package com.qingzhang.ledger.ui

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingzhang.ledger.AppViewModel
import com.qingzhang.ledger.data.AppTheme
import com.qingzhang.ledger.data.TxnType
import com.qingzhang.ledger.widget.QuickRecordWidgetProvider

@Composable
fun SettingsScreen(
    vm: AppViewModel,
    onAccounts: () -> Unit,
    onCategories: () -> Unit,
    onTrash: () -> Unit = {},
    onMigrate: () -> Unit = {},
    onMortgage: () -> Unit = {},
    onGifts: () -> Unit = {},
    onOnlineUpdate: () -> Unit = {},
    bottomInset: Dp = 0.dp,
) {
    val data by vm.data.collectAsState()
    val ctx = LocalContext.current
    var budgetText by remember {
        mutableStateOf(if (data.monthlyBudgetCents > 0) formatYuanPlain(data.monthlyBudgetCents) else "")
    }
    // 外观配色默认收起，只有点击「当前：xxx」时才展开配色列表
    var themeExpanded by rememberSaveable { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            try {
                ctx.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(vm.exportJson().toByteArray(Charsets.UTF_8))
                }
                Toast.makeText(ctx, "已导出 JSON 文件", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(ctx, "导出失败：${e.message ?: "写入异常"}", Toast.LENGTH_LONG).show()
            }
        }
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri ->
        if (uri != null) {
            try {
                ctx.contentResolver.openOutputStream(uri)?.use { out ->
                    // 带 BOM，Excel 打开中文不乱码
                    out.write("\uFEFF".toByteArray(Charsets.UTF_8))
                    out.write(vm.exportCsv().toByteArray(Charsets.UTF_8))
                }
                Toast.makeText(ctx, "已导出 CSV 表格，可用 Excel 打开", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(ctx, "导出失败：${e.message ?: "写入异常"}", Toast.LENGTH_LONG).show()
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            try {
                val text = ctx.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                if (text == null) {
                    Toast.makeText(ctx, "读取文件失败", Toast.LENGTH_SHORT).show()
                } else {
                    val err = vm.importJson(text)
                    if (err == null) {
                        val now = vm.data.value
                        budgetText = if (now.monthlyBudgetCents > 0) formatYuanPlain(now.monthlyBudgetCents) else ""
                        Toast.makeText(ctx, "导入成功：${now.txns.size} 笔流水、${now.accounts.size} 个账户", Toast.LENGTH_LONG).show()
                    } else {
                        Toast.makeText(ctx, err, Toast.LENGTH_LONG).show()
                    }
                }
            } catch (e: Exception) {
                Toast.makeText(ctx, "读取文件失败：${e.message ?: "未知错误"}", Toast.LENGTH_LONG).show()
            }
        }
    }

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
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PageTitle(title = "设置")

            // 预算
            QCard {
                Text("每月预算", color = TextMainC, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    QTextField(
                        value = budgetText,
                        onValueChange = { budgetText = it },
                        modifier = Modifier.weight(1f),
                        placeholder = "例如 3000",
                        keyboardType = KeyboardType.Decimal,
                    )
                    Spacer(Modifier.width(10.dp))
                    QButton(
                        text = "保存",
                        onClick = {
                            if (budgetText.isBlank()) {
                                vm.setBudget(0L)
                                Toast.makeText(ctx, "已清空预算", Toast.LENGTH_SHORT).show()
                            } else {
                                val cents = parseYuanToCents(budgetText)
                                if (cents == null || cents < 0) {
                                    Toast.makeText(ctx, "请输入正确的金额", Toast.LENGTH_SHORT).show()
                                } else {
                                    vm.setBudget(cents)
                                    Toast.makeText(ctx, "预算已保存：${formatMoney(cents)}", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        modifier = Modifier.width(84.dp),
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    if (data.monthlyBudgetCents > 0) "当前预算：${formatMoney(data.monthlyBudgetCents)} / 月（清空后保存可取消预算）"
                    else "还没有设置预算。预算只用于首页和账单单月明细的进度提醒，不会限制记账。",
                    color = TextFaintC,
                    fontSize = 12.sp,
                )
            }

            // 记账偏好
            QCard(padding = 16.dp) {
                Text("记账偏好", color = TextMainC, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("默认记账类型", color = TextMainC, fontSize = 14.sp)
                        Spacer(Modifier.height(2.dp))
                        Text("打开「记一笔」时默认选中的类型", color = TextFaintC, fontSize = 12.sp)
                    }
                    PillTabs(
                        options = listOf(TxnType.EXPENSE to "支出", TxnType.INCOME to "收入"),
                        selected = data.defaultType,
                        onSelect = { vm.setDefaultType(it) },
                        modifier = Modifier.width(132.dp),
                    )
                }
                Spacer(Modifier.height(10.dp))
                Box(Modifier.fillMaxWidth().height(1.dp).background(LineC))
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("隐藏总金额", color = TextMainC, fontSize = 14.sp)
                        Spacer(Modifier.height(2.dp))
                        Text("开启后，概览页的总收支、流水金额、账单金额与资产管家的全部资产、净资产、负债以 •••• 显示", color = TextFaintC, fontSize = 12.sp)
                    }
                    Switch(
                        checked = data.hideAmounts,
                        onCheckedChange = { vm.setHideAmounts(it) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Bg,
                            checkedTrackColor = PrimaryC,
                            uncheckedThumbColor = TextDimC,
                            uncheckedTrackColor = Surface3C,
                            uncheckedBorderColor = LineC,
                        ),
                    )
                }
            }

            // 账户与分类
            QCard(padding = 6.dp) {
                LinkRow("资产管家", "查看全部资产、净资产、负债，新增、修改、删除账户", onAccounts)
                Box(Modifier.fillMaxWidth().padding(horizontal = 10.dp).height(1.dp).background(LineC))
                LinkRow("分类管理", "管理支出与收入分类的名称、图标和颜色", onCategories)
            }

            // 外观配色（独立功能栏，位于分类管理与数据管理之间；默认收起，点击「当前：xxx」才展开）
            QCard(padding = 16.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("外观配色", color = TextMainC, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            if (themeExpanded) "点击配色卡片，切换后全局立即生效"
                            else "点击右侧「当前」展开配色列表",
                            color = TextFaintC,
                            fontSize = 12.sp,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    val chipShape = RoundedCornerShape(10.dp)
                    Row(
                        modifier = Modifier
                            .clip(chipShape)
                            .background(if (themeExpanded) PrimaryC.copy(alpha = 0.16f) else Surface2C)
                            .border(
                                1.dp,
                                if (themeExpanded) PrimaryC.copy(alpha = 0.50f) else LineC,
                                chipShape,
                            )
                            .clickable { themeExpanded = !themeExpanded }
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "当前：${data.theme.label}",
                            color = PrimaryC,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            if (themeExpanded) "▴" else "▾",
                            color = PrimaryC,
                            fontSize = 12.sp,
                        )
                    }
                }
                if (themeExpanded) {
                    Spacer(Modifier.height(12.dp))
                    val themeOptions = listOf(
                        AppTheme.WARM_NIGHT,
                        AppTheme.FOREST,
                        AppTheme.GRAPHITE,
                        AppTheme.PAPER,
                        AppTheme.MIDNIGHT,
                    )
                    themeOptions.chunked(2).forEachIndexed { rowIndex, rowThemes ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            rowThemes.forEach { theme ->
                                ThemeOptionTile(
                                    theme = theme,
                                    selected = data.theme == theme,
                                    onClick = {
                                        if (data.theme != theme) {
                                            vm.setTheme(theme)
                                            Toast.makeText(ctx, "已切换配色：${theme.label}", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (rowThemes.size == 1) Spacer(Modifier.weight(1f))
                        }
                        if (rowIndex < 2) Spacer(Modifier.height(10.dp))
                    }
                }
            }

            // 数据管理
            QCard(padding = 6.dp) {
                Text(
                    "数据管理",
                    color = TextDimC,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(start = 10.dp, top = 10.dp, bottom = 2.dp),
                )
                LinkRow("导出为 JSON 文件", "完整备份，可用于换机或从下方导入还原", onClick = {
                    exportLauncher.launch("qingzhang-backup.json")
                })
                Divider()
                LinkRow("导出为 CSV 表格", "生成可用 Excel / WPS 打开的流水明细表", onClick = {
                    exportCsvLauncher.launch("qingzhang-txns.csv")
                })
                Divider()
                LinkRow("从 JSON 文件导入", "导入前会自动备份当前数据，格式不符不会覆盖", onClick = {
                    importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                })
                Divider()
                LinkRow("数据迁移", "把一个分类下的流水批量迁移到另一个分类", onMigrate)
                Divider()
                LinkRow(
                    "回收站（数据恢复）",
                    if (data.trash.isEmpty()) "删除的流水保留 ${AppViewModel.TRASH_DAYS} 天，当前为空"
                    else "当前有 ${data.trash.size} 条已删除流水，可恢复或彻底删除",
                    onTrash,
                )
            }

            // 实用工具
            QCard(padding = 6.dp) {
                Text(
                    "实用工具",
                    color = TextDimC,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(start = 10.dp, top = 10.dp, bottom = 2.dp),
                )
                LinkRow(
                    "人情簿",
                    "记录我送出的与收到的人情往来，按人查询明细",
                    onClick = onGifts,
                )
                Divider()
                LinkRow(
                    "添加桌面小组件",
                    "添加「轻账 · 快捷记一笔」2×2 卡片，桌面直接记账",
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            val manager = AppWidgetManager.getInstance(ctx)
                            if (manager.isRequestPinAppWidgetSupported) {
                                val requested = manager.requestPinAppWidget(
                                    ComponentName(ctx, QuickRecordWidgetProvider::class.java),
                                    null,
                                    null,
                                )
                                if (!requested) {
                                    Toast.makeText(
                                        ctx,
                                        "无法自动添加，请长按桌面空白处添加「轻账 · 快捷记一笔」",
                                        Toast.LENGTH_LONG,
                                    ).show()
                                }
                            } else {
                                Toast.makeText(
                                    ctx,
                                    "当前桌面不支持一键添加，请长按桌面空白处添加「轻账 · 快捷记一笔」",
                                    Toast.LENGTH_LONG,
                                ).show()
                            }
                        } else {
                            Toast.makeText(
                                ctx,
                                "请长按桌面空白处添加「轻账 · 快捷记一笔」",
                                Toast.LENGTH_LONG,
                            ).show()
                        }
                    },
                )
                Divider()
                LinkRow("房贷计算器", "等额本息 / 等额本金，纯本地计算", onMortgage)
                Divider()
                LinkRow(
                    "在线更新",
                    "当前 v${com.qingzhang.ledger.BuildConfig.VERSION_NAME} · 从 GitHub 检查正式版更新",
                    onClick = onOnlineUpdate,
                )
            }

            // 关于
            QCard {
                Text("轻账 ${com.qingzhang.ledger.BuildConfig.VERSION_NAME}", color = TextMainC, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                Text("日常记账数据只保存在本机 ledger.json 中，不上传服务器。", color = TextDimC, fontSize = 13.sp)
                Spacer(Modifier.height(4.dp))
                Text("平时记账无需联网；仅在你手动使用「在线更新」时访问 GitHub，安装更新需系统「安装未知应用」授权。没有会员、广告和返现。", color = TextDimC, fontSize = 13.sp)
            }

            Spacer(Modifier.height(12.dp + bottomInset))
        }
    }
}

/** 配色选项卡片：上方是使用该配色绘制的迷你界面预览，下方是名称与特点 */
@Composable
private fun ThemeOptionTile(
    theme: AppTheme,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = paletteOf(theme)
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(if (selected) PrimaryC.copy(alpha = 0.10f) else Surface2C)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) PrimaryC else LineC,
                shape = shape,
            )
            .clickable(onClick = onClick)
            .padding(9.dp),
    ) {
        // 迷你预览：底色 + 主色圆点 + 文字条 + 小卡片
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(p.bg)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(p.primary),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(p.onPrimary),
                )
            }
            Spacer(Modifier.width(7.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.86f)
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(p.textMain.copy(alpha = 0.88f)),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.58f)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(p.textDim.copy(alpha = 0.72f)),
                )
            }
            Spacer(Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(p.surface)
                    .border(1.dp, p.line, RoundedCornerShape(6.dp)),
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    theme.label,
                    color = if (selected) PrimaryC else TextMainC,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
                Spacer(Modifier.height(1.dp))
                Text(
                    theme.desc,
                    color = TextFaintC,
                    fontSize = 11.sp,
                    maxLines = 1,
                )
            }
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(PrimaryC),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("✓", color = OnPrimaryC, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun Divider() {
    Box(Modifier.fillMaxWidth().padding(horizontal = 10.dp).height(1.dp).background(LineC))
}

@Composable
private fun LinkRow(title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = TextMainC, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, color = TextFaintC, fontSize = 12.sp)
        }
        Text("›", color = TextFaintC, fontSize = 20.sp)
    }
}