package com.qingzhang.ledger.ui

import android.widget.Toast
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DragHandle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.qingzhang.ledger.AppViewModel
import com.qingzhang.ledger.data.Category
import com.qingzhang.ledger.data.SeedData
import com.qingzhang.ledger.data.TxnType
import com.qingzhang.ledger.data.newId

/** 分类行卡片高度 68dp（44dp 内容 + 上下 12dp 内边距），行间距 10dp */
private val CATEGORY_ROW_HEIGHT = 68.dp
private val CATEGORY_ROW_SPACING = 10.dp

@Composable
fun CategoriesScreen(vm: AppViewModel, onBack: () -> Unit) {
    val data by vm.data.collectAsState()
    var tab by remember { mutableStateOf(TxnType.EXPENSE) }
    var dialogOpen by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Category?>(null) }

    val list = data.categories.filter { it.type == tab }

    // 拖拽排序期间不改变列表顺序（避免中断手势）：被拖卡片跟手移动，其余行用位移动画让位；松手后再写回顺序
    val localList = remember {
        mutableStateListOf<Category>().apply { addAll(data.categories.filter { it.type == tab }) }
    }
    var dragIndex by remember { mutableStateOf<Int?>(null) }
    var dragTarget by remember { mutableStateOf<Int?>(null) }
    var dragOffset by remember { mutableStateOf(0f) }
    var viewportHeightPx by remember { mutableStateOf(0) }
    val scrollState = rememberScrollState()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val stridePx = with(density) { (CATEGORY_ROW_HEIGHT + CATEGORY_ROW_SPACING).toPx() }
    val cardHeightPx = with(density) { CATEGORY_ROW_HEIGHT.toPx() }

    // 分类数据 / 类型切换时同步（拖拽中不打断）
    LaunchedEffect(list, tab) {
        if (dragIndex == null) {
            localList.clear()
            localList.addAll(list)
        }
    }
    LaunchedEffect(tab) {
        dragIndex = null
        dragTarget = null
        dragOffset = 0f
    }

    val startDrag: (Int) -> Unit = { idx ->
        if (idx in localList.indices) {
            dragIndex = idx
            dragTarget = idx
            dragOffset = 0f
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    val dragBy: (Float) -> Unit = { dy ->
        val idx = dragIndex
        if (idx != null && idx in localList.indices) {
            dragOffset += dy
            // 拖到列表上下边缘时自动滚动
            val visualTop = idx * stridePx + dragOffset - scrollState.value
            val edge = stridePx
            val scroll = when {
                visualTop < edge -> -stridePx / 10f
                visualTop + cardHeightPx > viewportHeightPx - edge -> stridePx / 10f
                else -> 0f
            }
            if (scroll != 0f) scrollState.dispatchRawDelta(scroll)
            // 指尖中心（内容坐标系）落在哪一行的槽位，就作为目标位置
            val centerContent = idx * stridePx + dragOffset + cardHeightPx / 2f
            dragTarget = (centerContent / stridePx).toInt().coerceIn(0, localList.lastIndex)
        }
    }

    val endDrag: () -> Unit = {
        val from = dragIndex
        val to = dragTarget
        dragIndex = null
        dragTarget = null
        dragOffset = 0f
        if (from != null && to != null && from != to && from in localList.indices && to in localList.indices) {
            val moved = localList.removeAt(from)
            localList.add(to, moved)
            vm.reorderCategories(tab, localList.map { it.id })
        }
    }

    val cancelDrag: () -> Unit = {
        dragIndex = null
        dragTarget = null
        dragOffset = 0f
    }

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
            title = "分类管理",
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

        // 支出 / 收入 切换（白胶囊选中，与「记一笔」一致）
        PillTabs(
            options = listOf(TxnType.EXPENSE to "支出分类", TxnType.INCOME to "收入分类"),
            selected = tab,
            onSelect = { tab = it },
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(12.dp))

        // 单列列表（用 key 保持拖拽中被移动行的组合状态，避免手势中断）
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .onSizeChanged { viewportHeightPx = it.height }
                .verticalScroll(scrollState)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(CATEGORY_ROW_SPACING),
        ) {
            if (localList.isEmpty()) {
                EmptyHint("还没有${if (tab == TxnType.EXPENSE) "支出" else "收入"}分类，点右上角添加")
            }
            localList.forEachIndexed { index, c ->
                key(c.id) {
                    val isDragging = dragIndex == index
                    val di = dragIndex
                    val dt = dragTarget
                    // 被拖卡片经过的行向反方向让出一个槽位，松手前不真正改动列表顺序
                    val shiftTarget = when {
                        di == null || dt == null || di == dt || isDragging -> 0f
                        di < dt && index > di && index <= dt -> -stridePx
                        dt < di && index >= dt && index < di -> stridePx
                        else -> 0f
                    }
                    val animatedShift by animateFloatAsState(targetValue = shiftTarget, label = "categoryShift")
                    CategoryRow(
                        category = c,
                        dragging = isDragging,
                        modifier = Modifier
                            .zIndex(if (isDragging) 2f else 0f)
                            .graphicsLayer {
                                translationY = if (isDragging) dragOffset else animatedShift
                                val s = if (isDragging) 1.02f else 1f
                                scaleX = s
                                scaleY = s
                                shadowElevation = if (isDragging) 12.dp.toPx() else 0f
                            },
                        onClick = { editing = c; dialogOpen = true },
                        dragModifier = Modifier.pointerInput(Unit) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = {
                                    val i = localList.indexOfFirst { it.id == c.id }
                                    if (i >= 0) startDrag(i)
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    dragBy(dragAmount.y)
                                },
                                onDragEnd = { endDrag() },
                                onDragCancel = { cancelDrag() },
                            )
                        },
                    )
                }
            }
            if (localList.isNotEmpty()) {
                Text(
                    "长按右侧把手拖动调整分类顺序，松手即保存；排序会同步到「记一笔」的分类宫格。点击分类可修改或删除，删除后原有流水会变成「未分类」。",
                    color = TextFaintC,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
    }

    if (dialogOpen) {
        CategoryEditDialog(
            initial = editing,
            type = tab,
            defaultColor = SeedData.colors[data.categories.size % SeedData.colors.size],
            onDismiss = { dialogOpen = false },
            onSave = { c ->
                if (editing == null) vm.addCategory(c) else vm.updateCategory(c)
                dialogOpen = false
            },
            onDelete = editing?.let { c ->
                {
                    vm.deleteCategory(c.id)
                    dialogOpen = false
                }
            },
        )
    }
}

@Composable
private fun CategoryRow(
    category: Category,
    dragging: Boolean,
    onClick: () -> Unit,
    dragModifier: Modifier,
    modifier: Modifier = Modifier,
) {
    QCard(
        modifier = modifier,
        padding = 12.dp,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            EmojiBadge(category.emoji, category.colorArgb, 40.dp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    category.name,
                    color = TextMainC,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (category.tags.isNotEmpty()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        category.tags.joinToString("  ") { "#$it" },
                        color = TextFaintC,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = dragModifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.DragHandle,
                    contentDescription = "拖动排序",
                    tint = if (dragging) PrimaryC else TextFaintC,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
    }
}

@Composable
private fun CategoryEditDialog(
    initial: Category?,
    type: TxnType,
    defaultColor: Long,
    onDismiss: () -> Unit,
    onSave: (Category) -> Unit,
    onDelete: (() -> Unit)?,
) {
    val ctx = LocalContext.current
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var emoji by remember { mutableStateOf(initial?.emoji ?: "📝") }
    var color by remember { mutableStateOf(initial?.colorArgb ?: defaultColor) }
    var confirmDelete by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceC,
        title = {
            Text(
                if (initial == null) "添加${if (type == TxnType.EXPENSE) "支出" else "收入"}分类" else "编辑分类",
                color = TextMainC,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val preview = if (emoji.isBlank()) "📝" else emoji
                    EmojiBadge(preview, color, 46.dp)
                    Spacer(Modifier.width(10.dp))
                    QTextField(
                        value = emoji,
                        onValueChange = { emoji = it.take(4) },
                        modifier = Modifier.width(110.dp),
                        placeholder = "图标",
                    )
                    Spacer(Modifier.width(10.dp))
                    QTextField(
                        value = name,
                        onValueChange = { name = it.take(8) },
                        modifier = Modifier.weight(1f),
                        placeholder = "分类名称",
                    )
                }
                Text("颜色", color = TextDimC, fontSize = 12.sp)
                ColorPicker(selected = color, onSelect = { color = it }, colors = SeedData.colors)
                if (initial != null && initial.tags.isNotEmpty()) {
                    Text(
                        "专属标签：" + initial.tags.joinToString(" ") { "#$it" } + "（在记一笔中管理）",
                        color = TextFaintC,
                        fontSize = 12.sp,
                    )
                }
                if (onDelete != null && !confirmDelete) {
                    Text(
                        "删除这个分类",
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
                        Text("确认删除？流水将变为未分类", color = RedC, fontSize = 12.sp, modifier = Modifier.weight(1f))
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
                    Toast.makeText(ctx, "请输入分类名称", Toast.LENGTH_SHORT).show()
                } else {
                    onSave(
                        Category(
                            id = initial?.id ?: newId(),
                            name = n,
                            type = initial?.type ?: type,
                            emoji = if (emoji.isBlank()) "📝" else emoji,
                            colorArgb = color,
                            tags = initial?.tags ?: emptyList(),
                            notes = initial?.notes ?: emptyList(),
                            hiddenNotes = initial?.hiddenNotes ?: emptyList(),
                        )
                    )
                }
            }) { Text("保存", color = PrimaryC, fontWeight = FontWeight.SemiBold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消", color = TextDimC) }
        },
    )
}