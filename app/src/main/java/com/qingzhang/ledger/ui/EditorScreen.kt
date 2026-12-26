package com.qingzhang.ledger.ui

import android.app.DatePickerDialog
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingzhang.ledger.AppViewModel
import com.qingzhang.ledger.data.AppData
import com.qingzhang.ledger.data.Category
import com.qingzhang.ledger.data.Txn
import com.qingzhang.ledger.data.TxnType
import com.qingzhang.ledger.data.builtInCategoryNotes
import com.qingzhang.ledger.data.newId
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

// ---------- 记一笔界面：沿用轻账当前配色 + 顶部氛围光（随「设置 → 外观配色」切换） ----------
private val EditorGlow: Color get() = EditorGlowC
private val EdSurface: Color get() = Surface2C
private val EdSurfaceDeep: Color get() = SurfaceC
private val EdLine: Color get() = LineC
private val EdLineSoft: Color get() = LineSoftC
private val EdText: Color get() = TextMainC
private val EdSub: Color get() = TextDimC
private val EdFaint: Color get() = TextFaintC
private val EdPrimary: Color get() = KeyPrimaryC
private val EdOnPrimary: Color get() = OnKeyPrimaryC
private val EdPrimaryPressed: Color get() = KeyPrimaryPressedC
private val EdDanger: Color get() = RedC
private val KeyCellBg: Color get() = KeyBgC
private val KeyCellPressed: Color get() = KeyPressedC
private val KeyDivider: Color get() = Bg

@Composable
fun EditorScreen(
    vm: AppViewModel,
    txnId: String?,
    onBack: () -> Unit,
    onManageCategories: () -> Unit,
    initialCategoryId: String? = null,
) {
    val data by vm.data.collectAsState()
    val ctx = LocalContext.current
    val existing = remember { data.txns.firstOrNull { it.id == txnId } }
    // 桌面小组件快捷分类入口：预先选中对应分类（并跟随该分类的收支类型）
    val initialCat = remember(initialCategoryId) {
        initialCategoryId?.let { id -> data.categories.firstOrNull { it.id == id && it.type != TxnType.TRANSFER } }
    }

    var type by remember {
        mutableStateOf(existing?.type ?: initialCat?.type ?: data.defaultType)
    }
    var amountText by remember { mutableStateOf(if (existing != null) formatYuanPlain(existing.amountCents) else "") }
    // 刚按过「=」得到计算结果：此时再输入数字 / 小数点会直接开始新的金额
    var justEvaluated by remember { mutableStateOf(false) }
    var categoryId by remember { mutableStateOf(existing?.categoryId ?: initialCat?.id) }
    // 账户 / 日期 / 时间 / 标签不再在记一笔界面展示：新记录默认取第一个账户与当前时间；编辑旧记录时原值保持不变
    var accountId by remember { mutableStateOf(existing?.accountId ?: data.accounts.firstOrNull()?.id ?: "") }
    var toAccountId by remember { mutableStateOf(existing?.toAccountId) }
    var timeMillis by remember { mutableStateOf(existing?.timeMillis ?: System.currentTimeMillis()) }
    var deleteConfirm by remember { mutableStateOf(false) }
    var noteDialogOpen by remember { mutableStateOf(false) }

    // 每个分类各自保存一份备注草稿，切换分类互不串内容、也不丢失已输入内容
    val noteDrafts = remember(existing?.id) {
        mutableStateMapOf<String, String>().apply {
            existing?.let {
                val k = if (it.type == TxnType.TRANSFER) TRANSFER_NOTE_KEY else (it.categoryId ?: NO_CATEGORY_NOTE_KEY)
                if (it.note.isNotBlank()) put(k, it.note)
            }
        }
    }

    val catType = if (type == TxnType.INCOME) TxnType.INCOME else TxnType.EXPENSE
    val categories = data.categories.filter { it.type == catType }
    val selCat = categories.firstOrNull { it.id == categoryId } ?: categories.firstOrNull()
    val noteKey = when {
        type == TxnType.TRANSFER -> TRANSFER_NOTE_KEY
        selCat != null -> selCat.id
        else -> NO_CATEGORY_NOTE_KEY
    }
    val currentNote = noteDrafts[noteKey].orEmpty()
    val noteHistory = buildNoteHistory(data, type, selCat)

    val save: (Boolean) -> Unit = { again ->
        val cents = evalAmountCents(amountText)
        val noteText = noteDrafts[noteKey].orEmpty().trim()
        if (cents == null || cents <= 0L) {
            Toast.makeText(ctx, "请输入有效金额", Toast.LENGTH_SHORT).show()
        } else if (type == TxnType.TRANSFER && (toAccountId == null || toAccountId == accountId)) {
            Toast.makeText(ctx, "转账需要至少两个不同账户", Toast.LENGTH_SHORT).show()
        } else {
            val cat = if (type == TxnType.TRANSFER) null else (selCat?.id ?: categories.firstOrNull()?.id)
            // 备注按分类记入历史，下次点击备注可快速选择；分类之间彼此隔离
            if (cat != null && noteText.isNotEmpty()) vm.addCategoryNotes(cat, listOf(noteText))
            if (type == TxnType.TRANSFER && noteText.isNotEmpty() && noteText in data.hiddenTransferNotes) {
                vm.unhideTransferNote(noteText)
            }
            val txn = Txn(
                id = existing?.id ?: newId(),
                type = type,
                amountCents = cents,
                categoryId = cat,
                accountId = accountId,
                toAccountId = if (type == TxnType.TRANSFER) toAccountId else null,
                timeMillis = timeMillis,
                note = noteText,
                // 标签入口已移除；编辑旧记录时原标签静默保留，避免丢失数据
                tags = existing?.tags ?: emptyList(),
            )
            if (existing != null) {
                vm.updateTxn(txn)
                Toast.makeText(ctx, "已保存修改", Toast.LENGTH_SHORT).show()
            } else {
                vm.addTxn(txn)
                val label = when (type) {
                    TxnType.EXPENSE -> "支出"
                    TxnType.INCOME -> "收入"
                    TxnType.TRANSFER -> "转账"
                }
                Toast.makeText(ctx, "已记一笔 · $label ${formatMoney(cents)}", Toast.LENGTH_SHORT).show()
            }
            if (again) {
                amountText = ""
                justEvaluated = false
                noteDrafts.remove(noteKey)
                timeMillis = System.currentTimeMillis()
            } else {
                onBack()
            }
        }
    }

    ScreenGlow(accent = EditorGlow) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .navigationBarsPadding(),
        ) {
            // 顶栏：关闭 / 类型切换 / 再记 / 删除
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                EditorCircleButton(
                    icon = Icons.Outlined.Close,
                    contentDescription = "关闭",
                    onClick = onBack,
                )
                Spacer(Modifier.weight(1f))
                EditorTypeTabs(
                    selected = type,
                    onSelect = { t ->
                        if (type != t) {
                            type = t
                            if (t != TxnType.TRANSFER) {
                                categoryId = data.categories.firstOrNull { it.type == t }?.id
                            } else {
                                if (toAccountId == null || toAccountId == accountId) {
                                    toAccountId = data.accounts.firstOrNull { it.id != accountId }?.id
                                }
                            }
                        }
                    },
                    modifier = Modifier.width(198.dp),
                )
                Spacer(Modifier.weight(1f))
                EditorPillButton(text = "再记", onClick = { save(true) })
                if (existing != null) {
                    Spacer(Modifier.width(6.dp))
                    EditorCircleButton(
                        icon = Icons.Outlined.DeleteOutline,
                        contentDescription = "删除",
                        onClick = { deleteConfirm = true },
                        tint = EdDanger,
                    )
                }
            }

            // 中间滚动区：选中分类徽章 + 分类宫格
            if (type != TxnType.TRANSFER) {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    item {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            if (selCat != null) {
                                val c = selCat.colorArgb.toComposeColor()
                                Box(
                                    modifier = Modifier
                                        .size(50.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(c),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(selCat.emoji, fontSize = 25.sp)
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    selCat.name,
                                    color = EdText,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(50.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(EdSurface)
                                        .border(1.dp, EdLine, RoundedCornerShape(16.dp)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text("🍽️", fontSize = 24.sp)
                                }
                                Spacer(Modifier.height(6.dp))
                                Text("未选择分类", color = EdSub, fontSize = 14.sp)
                            }
                            Spacer(Modifier.height(14.dp))

                            if (categories.isEmpty()) {
                                Text(
                                    "还没有分类，点下方「管理」添加",
                                    color = EdFaint,
                                    fontSize = 13.sp,
                                    modifier = Modifier.padding(12.dp),
                                )
                            }
                            // 分类 + 末尾「管理」入口
                            val gridItems: List<Category?> = categories + listOf<Category?>(null)
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                gridItems.chunked(5).forEach { rowItems ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        rowItems.forEach { c ->
                                            if (c == null) {
                                                ManageTile(
                                                    onClick = onManageCategories,
                                                    modifier = Modifier.weight(1f),
                                                )
                                            } else {
                                                CategoryTile(
                                                    item = c,
                                                    selected = c.id == (selCat?.id),
                                                    onClick = {
                                                        if (categoryId != c.id) categoryId = c.id
                                                    },
                                                    modifier = Modifier.weight(1f),
                                                )
                                            }
                                        }
                                        repeat(5 - rowItems.size) { Spacer(Modifier.weight(1f)) }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(17.dp))
                                .background(Surface2C)
                                .border(1.dp, EdLineSoft, RoundedCornerShape(17.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("🔁", fontSize = 25.sp)
                        }
                        Spacer(Modifier.height(8.dp))
                        Text("转账", color = EdText, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(3.dp))
                        Text("默认使用前两个账户", color = EdFaint, fontSize = 12.sp)
                    }
                }
            }

            // 金额：位于备注与键盘正上方，右对齐显示
            val display = if (amountText.isEmpty()) "0.00" else amountText
            val amountFont = when {
                amountText.length > 12 -> 26.sp
                amountText.length > 8 -> 30.sp
                else -> 36.sp
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    display,
                    color = EdText,
                    fontSize = amountFont,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 40.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // 备注整行：点击弹出当前分类的历史备注快速选择，分类之间彼此隔离
            EditorNoteRow(note = currentNote, onClick = { noteDialogOpen = true })

            Spacer(Modifier.height(10.dp))

            // 4×4 键盘（保持原布局，颜色改回深色主题）
            // 金额里有 + / − 尚未计算时，右下角主按钮变为「=」；按「=」算出具体金额后恢复为「完成」，再按才计入账本
            val pendingCalc = amountText.contains('+') || amountText.contains('-')
            // 「今天」按钮：点击弹出日期选择器（只选日期，不选时间；时分沿用当前记录的时间）
            val onPickDate: () -> Unit = {
                val cur = Instant.ofEpochMilli(timeMillis).atZone(ZoneId.systemDefault()).toLocalDateTime()
                DatePickerDialog(
                    ctx,
                    { _, y, m, day ->
                        val picked = LocalDate.of(y, m + 1, day)
                        timeMillis = LocalDateTime.of(y, m + 1, day, cur.hour, cur.minute, 0, 0)
                            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                        Toast.makeText(ctx, "已选择 ${dayLabel(picked)}", Toast.LENGTH_SHORT).show()
                    },
                    cur.year,
                    cur.monthValue - 1,
                    cur.dayOfMonth,
                ).show()
            }
            EditorKeypad(
                onDigit = { k ->
                    amountText = if (justEvaluated) k else appendDigit(amountText, k)
                    justEvaluated = false
                },
                onDot = {
                    amountText = if (justEvaluated) "0." else appendDot(amountText)
                    justEvaluated = false
                },
                onBackspace = {
                    amountText = amountText.dropLast(1)
                    justEvaluated = false
                },
                onPlus = {
                    amountText = appendOperator(amountText, '+')
                    justEvaluated = false
                },
                onMinus = {
                    amountText = appendOperator(amountText, '-')
                    justEvaluated = false
                },
                onPickDate = onPickDate,
                onDone = {
                    if (pendingCalc) {
                        val cents = evalAmountCents(amountText)
                        if (cents == null) {
                            Toast.makeText(ctx, "请输入有效金额", Toast.LENGTH_SHORT).show()
                        } else {
                            amountText = formatYuanPlain(cents)
                            justEvaluated = true
                        }
                    } else {
                        save(false)
                    }
                },
                showEquals = pendingCalc,
            )
            Spacer(Modifier.height(14.dp))
        }
    }

    // 备注选择弹窗：显示当前分类的历史备注（含餐饮内置的早餐/午餐/晚餐），也支持直接输入
    if (noteDialogOpen) {
        NoteDialog(
            categoryName = if (type == TxnType.TRANSFER) "转账" else (selCat?.name ?: "未分类"),
            history = noteHistory,
            initial = currentNote,
            onDismiss = { noteDialogOpen = false },
            onApply = { value ->
                val v = value.trim()
                if (v.isEmpty()) noteDrafts.remove(noteKey) else noteDrafts[noteKey] = v
                noteDialogOpen = false
            },
            onDeleteConfirmed = { item ->
                // 删除确认直接在当前备注弹窗内完成，不关闭 / 重开窗口，避免界面闪烁
                if (type == TxnType.TRANSFER) {
                    vm.deleteTransferNote(item)
                } else {
                    selCat?.let { vm.deleteCategoryNote(it.id, item) }
                }
                if (noteDrafts[noteKey]?.trim() == item) noteDrafts.remove(noteKey)
                Toast.makeText(ctx, "已删除历史备注", Toast.LENGTH_SHORT).show()
            },
        )
    }

    if (deleteConfirm) {
        AlertDialog(
            onDismissRequest = { deleteConfirm = false },
            containerColor = SurfaceC,
            title = { Text("删除这条记录？", color = TextMainC, fontSize = 18.sp, fontWeight = FontWeight.Bold) },
            text = { Text("删除后会移入回收站，${AppViewModel.TRASH_DAYS} 天内可在「设置 → 回收站」恢复。", color = TextDimC, fontSize = 14.sp) },
            confirmButton = {
                TextButton(onClick = {
                    deleteConfirm = false
                    existing?.let { vm.deleteTxn(it.id) }
                    onBack()
                }) { Text("删除", color = RedC, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirm = false }) { Text("取消", color = TextDimC) }
            },
        )
    }
}

private const val TRANSFER_NOTE_KEY = "__transfer__"
private const val NO_CATEGORY_NOTE_KEY = "__none__"

/** 当前分类可快速选择的备注：内置备注 + 分类保存的备注历史 + 该分类历史流水的备注（分类间互相隔离） */
private fun buildNoteHistory(data: AppData, type: TxnType, cat: Category?): List<String> {
    val out = linkedSetOf<String>()
    if (type == TxnType.TRANSFER) {
        val hiddenTransfer = data.hiddenTransferNotes.map { it.trim() }.toSet()
        (data.txns + data.trash.map { it.txn })
            .filter { it.type == TxnType.TRANSFER && it.note.isNotBlank() && it.note.trim() !in hiddenTransfer }
            .sortedByDescending { it.timeMillis }
            .forEach { out.add(it.note.trim()) }
        return out.toList()
    }
    if (cat == null) return emptyList()
    val hidden = cat.hiddenNotes.map { it.trim() }.toSet()
    builtInCategoryNotes(cat.name).forEach { if (it !in hidden) out.add(it) }
    cat.notes.forEach { val v = it.trim(); if (v.isNotEmpty() && v !in hidden) out.add(v) }
    (data.txns + data.trash.map { it.txn })
        .filter { it.categoryId == cat.id && it.note.isNotBlank() }
        .sortedByDescending { it.timeMillis }
        .forEach { val v = it.note.trim(); if (v !in hidden) out.add(v) }
    return out.toList()
}

// ---------------- 深色记一笔组件 ----------------

@Composable
private fun EditorCircleButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    tint: Color = EdText,
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(EdSurfaceDeep.copy(alpha = 0.86f))
            .border(1.dp, EdLine, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun EditorPillButton(text: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .height(36.dp)
            .clip(CircleShape)
            .background(EdSurfaceDeep.copy(alpha = 0.86f))
            .border(1.dp, EdLine, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = EdText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun EditorTypeTabs(
    selected: TxnType,
    onSelect: (TxnType) -> Unit,
    modifier: Modifier = Modifier,
) {
    val options = listOf(
        TxnType.EXPENSE to "支出",
        TxnType.INCOME to "收入",
        TxnType.TRANSFER to "转账",
    )
    Row(
        modifier = modifier
            .height(36.dp)
            .clip(CircleShape)
            .background(EdSurfaceDeep.copy(alpha = 0.86f))
            .border(1.dp, EdLine, CircleShape)
            .padding(3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEach { (t, label) ->
            val sel = t == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(if (sel) EdPrimary else Color.Transparent)
                    .clickable { onSelect(t) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    color = if (sel) EdOnPrimary else EdSub,
                    fontSize = 13.sp,
                    fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Medium,
                )
            }
        }
    }
}

/** 备注整行：深色圆角条，点击弹出历史备注选择弹窗 */
@Composable
private fun EditorNoteRow(note: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp)
            .height(40.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(KeyCellBg)
            .border(1.dp, EdLine, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(start = 12.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("备注：", color = EdText, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
        Text(
            text = if (note.isEmpty()) "点击填写备注" else note,
            color = if (note.isEmpty()) EdFaint else EdText,
            fontSize = 13.5.sp,
            fontWeight = if (note.isEmpty()) FontWeight.Normal else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text("▾", color = EdFaint, fontSize = 13.sp)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NoteDialog(
    categoryName: String,
    history: List<String>,
    initial: String,
    onDismiss: () -> Unit,
    onApply: (String) -> Unit,
    onDeleteConfirmed: (String) -> Unit,
) {
    var input by remember { mutableStateOf(initial) }
    var pendingDelete by remember { mutableStateOf<String?>(null) }
    val focusManager = LocalFocusManager.current
    val deleting = pendingDelete
    val scopeName = if (categoryName == "转账") "转账" else "「$categoryName」"
    AlertDialog(
        onDismissRequest = {
            // 删除确认中按返回 / 点外部：退回备注列表而不是直接关掉整个弹窗
            if (pendingDelete != null) pendingDelete = null else onDismiss()
        },
        containerColor = SurfaceC,
        title = {
            if (deleting != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(RedC.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = null,
                            tint = RedC,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Text("删除历史备注？", color = TextMainC, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("备注", color = TextMainC, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(6.dp))
                    Text("· $categoryName", color = TextDimC, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
            }
        },
        text = {
            if (deleting != null) {
                // 删除确认：同一个弹窗窗口内切换为紧凑的确认布局，避免关闭 / 重开窗口造成闪烁
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Surface2C)
                            .border(1.dp, LineC, RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "「$deleting」",
                            color = TextMainC,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(categoryName, color = TextFaintC, fontSize = 12.sp)
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "仅从${scopeName}的历史备注中移除，之后不再作为快捷选项出现。",
                        color = TextDimC,
                        fontSize = 13.5.sp,
                        lineHeight = 20.sp,
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(GreenC.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("✓", color = GreenC, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.width(8.dp))
                        Text("已有流水里的备注内容不会受影响", color = TextDimC, fontSize = 12.5.sp)
                    }
                }
            } else {
                Column {
                    Text("点击快速使用，长按可删除；也可直接输入", color = TextFaintC, fontSize = 11.5.sp)
                    Spacer(Modifier.height(8.dp))
                    QTextField(
                        value = input,
                        onValueChange = { if (it.length <= 40) input = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = "输入备注",
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("历史备注", color = TextMainC, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.width(6.dp))
                        Text("仅「$categoryName」分类", color = TextFaintC, fontSize = 11.sp, modifier = Modifier.weight(1f))
                        if (history.isNotEmpty()) {
                            Text("${history.size} 条", color = TextFaintC, fontSize = 11.sp)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    if (history.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Surface2C)
                                .padding(12.dp),
                        ) {
                            Text("暂无历史备注，保存后会自动记住", color = TextFaintC, fontSize = 13.sp)
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 260.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            history.forEach { item ->
                                val selected = item == input.trim()
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (selected) PrimaryC.copy(alpha = 0.18f) else Surface2C)
                                        .border(
                                            1.dp,
                                            if (selected) PrimaryC.copy(alpha = 0.55f) else Color.Transparent,
                                            RoundedCornerShape(12.dp),
                                        )
                                        .combinedClickable(
                                            onClick = { onApply(item) },
                                            onLongClick = {
                                                focusManager.clearFocus()
                                                pendingDelete = item
                                            },
                                        )
                                        .padding(horizontal = 12.dp, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        item,
                                        color = TextMainC,
                                        fontSize = 14.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (selected) {
                                        Text("✓", color = PrimaryC, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    } else {
                                        Text("使用", color = PrimaryC, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (deleting != null) {
                Button(
                    onClick = {
                        if (input.trim() == deleting) input = ""
                        onDeleteConfirmed(deleting)
                        pendingDelete = null
                    },
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RedC,
                        contentColor = OnDangerC,
                    ),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 0.dp),
                ) { Text("删除", fontSize = 14.sp, fontWeight = FontWeight.Bold) }
            } else {
                TextButton(onClick = { onApply(input.trim()) }) {
                    Text("确定", color = PrimaryC, fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            if (deleting != null) {
                TextButton(onClick = { pendingDelete = null }) { Text("取消", color = TextDimC) }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (initial.isNotEmpty() || input.isNotEmpty()) {
                        TextButton(onClick = { onApply("") }) { Text("清空", color = TextDimC) }
                    }
                    TextButton(onClick = onDismiss) { Text("取消", color = TextDimC) }
                }
            }
        },
    )
}

@Composable
private fun EditorKeypad(
    onDigit: (String) -> Unit,
    onDot: () -> Unit,
    onBackspace: () -> Unit,
    onPlus: () -> Unit,
    onMinus: () -> Unit,
    onPickDate: () -> Unit,
    onDone: () -> Unit,
    showEquals: Boolean = false,
) {
    val rowHeight = 58.dp
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(rowHeight * 4)
            .background(KeyCellBg),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 第 1 行：7 8 9 今天
            Row(modifier = Modifier.fillMaxWidth().height(rowHeight)) {
                KeypadCell(label = "7", modifier = Modifier.weight(1f)) { onDigit("7") }
                KeypadCell(label = "8", modifier = Modifier.weight(1f)) { onDigit("8") }
                KeypadCell(label = "9", modifier = Modifier.weight(1f)) { onDigit("9") }
                KeypadCell(
                    modifier = Modifier.weight(1f),
                    content = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TodayCalendarGlyph()
                            Spacer(Modifier.width(5.dp))
                            Text("今天", color = EdText, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                        }
                    },
                    onClick = onPickDate,
                )
            }
            // 第 2 行：4 5 6 +
            Row(modifier = Modifier.fillMaxWidth().height(rowHeight)) {
                KeypadCell(label = "4", modifier = Modifier.weight(1f)) { onDigit("4") }
                KeypadCell(label = "5", modifier = Modifier.weight(1f)) { onDigit("5") }
                KeypadCell(label = "6", modifier = Modifier.weight(1f)) { onDigit("6") }
                KeypadCell(label = "+", modifier = Modifier.weight(1f), fontSize = 24) { onPlus() }
            }
            // 第 3 行：1 2 3 −
            Row(modifier = Modifier.fillMaxWidth().height(rowHeight)) {
                KeypadCell(label = "1", modifier = Modifier.weight(1f)) { onDigit("1") }
                KeypadCell(label = "2", modifier = Modifier.weight(1f)) { onDigit("2") }
                KeypadCell(label = "3", modifier = Modifier.weight(1f)) { onDigit("3") }
                KeypadCell(label = "−", modifier = Modifier.weight(1f), fontSize = 24) { onMinus() }
            }
            // 第 4 行：. 0 ⌫ 完成（白色主按钮，延续原深色主题）
            Row(modifier = Modifier.fillMaxWidth().height(rowHeight)) {
                KeypadCell(label = ".", modifier = Modifier.weight(1f)) { onDot() }
                KeypadCell(label = "0", modifier = Modifier.weight(1f)) { onDigit("0") }
                KeypadCell(label = "⌫", modifier = Modifier.weight(1f), fontSize = 22) { onBackspace() }
                KeypadCell(
                    modifier = Modifier.weight(1f),
                    bg = EdPrimary,
                    bgPressed = EdPrimaryPressed,
                    content = {
                        Text(
                            if (showEquals) "=" else "完成",
                            color = EdOnPrimary,
                            fontSize = if (showEquals) 24.sp else 16.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    },
                    onClick = onDone,
                )
            }
        }
        // 细分隔线（覆盖在按键之上，保证白色「完成 / =」键边缘也有清晰分隔）
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 1.dp.toPx()
            val colW = size.width / 4f
            val rowH = size.height / 4f
            for (i in 1..3) {
                drawLine(KeyDivider, Offset(colW * i, 0f), Offset(colW * i, size.height), strokeWidth = stroke)
                drawLine(KeyDivider, Offset(0f, rowH * i), Offset(size.width, rowH * i), strokeWidth = stroke)
            }
        }
    }
}

@Composable
private fun KeypadCell(
    modifier: Modifier = Modifier,
    label: String? = null,
    fontSize: Int = 23,
    bg: Color = KeyCellBg,
    bgPressed: Color = KeyCellPressed,
    content: @Composable () -> Unit = {},
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Box(
        modifier = modifier
            .fillMaxHeight()
            .background(if (pressed) bgPressed else bg)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (label != null) {
            Text(
                label,
                color = EdText,
                fontSize = fontSize.sp,
                fontWeight = if (label == "+" || label == "−") FontWeight.Medium else FontWeight.Normal,
            )
        } else {
            content()
        }
    }
}

@Composable
private fun TodayCalendarGlyph(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(18.dp)) {
        val w = size.width
        val h = size.height
        val stroke = 1.5.dp.toPx()
        val bodyTop = 2.4.dp.toPx()
        val bodyBottom = h - 0.8.dp.toPx()
        // 外框
        drawRoundRect(
            color = EdText,
            topLeft = Offset(1.dp.toPx(), bodyTop),
            size = Size(w - 2.dp.toPx(), bodyBottom - bodyTop),
            cornerRadius = CornerRadius(2.4.dp.toPx()),
            style = Stroke(stroke),
        )
        // 表头（应用主色点缀）
        drawRoundRect(
            color = PrimaryC,
            topLeft = Offset(2.6.dp.toPx(), bodyTop + 0.9.dp.toPx()),
            size = Size(w - 5.2.dp.toPx(), 4.0.dp.toPx()),
            cornerRadius = CornerRadius(1.0.dp.toPx()),
        )
        // 顶部装订环
        drawLine(EdText, Offset(w * 0.34f, 0.7.dp.toPx()), Offset(w * 0.34f, bodyTop + 2.dp.toPx()), strokeWidth = stroke)
        drawLine(EdText, Offset(w * 0.66f, 0.7.dp.toPx()), Offset(w * 0.66f, bodyTop + 2.dp.toPx()), strokeWidth = stroke)
        // 表头分隔线
        drawLine(
            EdText,
            Offset(1.dp.toPx(), bodyTop + 6.1.dp.toPx()),
            Offset(w - 1.dp.toPx(), bodyTop + 6.1.dp.toPx()),
            strokeWidth = 1.2.dp.toPx(),
        )
        // 日期小点
        val r = 0.95.dp.toPx()
        drawCircle(EdText, r, Offset(w * 0.34f, h * 0.72f))
        drawCircle(EdText, r, Offset(w * 0.66f, h * 0.72f))
    }
}

@Composable
private fun CategoryTile(
    item: Category,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = item.colorArgb.toComposeColor()
    Column(
        modifier = modifier.clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(if (selected) c else EdSurface)
                .border(
                    1.dp,
                    if (selected) Color.White.copy(alpha = 0.25f) else EdLine,
                    RoundedCornerShape(16.dp),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(item.emoji, fontSize = 24.sp)
        }
        Spacer(Modifier.height(5.dp))
        Text(
            item.name,
            color = if (selected) EdText else EdSub,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** 分类网格末尾的「管理」入口 */
@Composable
private fun ManageTile(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(EdSurface)
                .border(1.dp, EdLine, RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Text("⚙", fontSize = 23.sp, color = EdSub)
        }
        Spacer(Modifier.height(5.dp))
        Text(
            "管理",
            color = EdSub,
            fontSize = 11.sp,
            maxLines = 1,
            textAlign = TextAlign.Center,
        )
    }
}

// ---------------- 金额输入辅助（计算器式） ----------------

private fun appendDigit(cur: String, k: String): String {
    val operand = cur.substringAfterLast('+').substringAfterLast('-')
    return when {
        operand == "0" -> cur.dropLast(1) + k
        operand.contains('.') -> if (operand.substringAfter('.').length < 2) cur + k else cur
        operand.length < 7 -> cur + k
        else -> cur
    }
}

private fun appendDot(cur: String): String {
    val operand = cur.substringAfterLast('+').substringAfterLast('-')
    if (operand.contains('.')) return cur
    return if (operand.isEmpty()) cur + "0." else if (cur.length < 18) cur + "." else cur
}

private fun appendOperator(cur: String, op: Char): String {
    if (cur.isEmpty()) return cur
    val last = cur.last()
    return when {
        last == '+' || last == '-' -> cur.dropLast(1) + op
        last == '.' -> cur.dropLast(1) + op
        cur.length >= 16 -> cur
        else -> cur + op
    }
}

/** 计算表达式（仅含数字、小数点、加减号）并四舍五入为分；非法返回 null */
private fun evalAmountCents(expr: String): Long? {
    val s = expr.trim()
    if (s.isEmpty()) return null
    if (!s.matches(Regex("[0-9.+-]+"))) return null
    if (s.first() == '+' || s.first() == '-' || s.first() == '.') return null
    val parts = mutableListOf<BigDecimal>()
    val ops = mutableListOf<Char>()
    var start = 0
    for (i in s.indices) {
        val ch = s[i]
        if ((ch == '+' || ch == '-') && i > 0) {
            val seg = s.substring(start, i)
            if (!validNumber(seg)) return null
            parts += BigDecimal(seg)
            ops += ch
            start = i + 1
        }
    }
    val lastSeg = s.substring(start)
    if (!validNumber(lastSeg)) return null
    parts += BigDecimal(lastSeg)
    var acc = parts[0]
    ops.forEachIndexed { idx, op ->
        acc = if (op == '+') acc.add(parts[idx + 1]) else acc.subtract(parts[idx + 1])
    }
    if (acc.signum() <= 0) return null
    return try {
        acc.movePointRight(2).setScale(0, RoundingMode.HALF_UP).toLong()
    } catch (e: Exception) {
        null
    }
}

private fun validNumber(seg: String): Boolean {
    if (seg.isEmpty() || seg == ".") return false
    if (seg.count { it == '.' } > 1) return false
    return seg.all { it.isDigit() || it == '.' }
}