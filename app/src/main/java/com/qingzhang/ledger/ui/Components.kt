package com.qingzhang.ledger.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingzhang.ledger.data.AppData
import com.qingzhang.ledger.data.Txn
import com.qingzhang.ledger.data.TxnType
import com.qingzhang.ledger.data.accountName
import com.qingzhang.ledger.data.categoryColor
import com.qingzhang.ledger.data.categoryEmoji
import com.qingzhang.ledger.data.categoryName
import kotlin.math.abs

// ---------------- 卡片 ----------------

@Composable
fun QCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    padding: Dp = 18.dp,
    radius: Dp = 24.dp,
    bg: Color = SurfaceC,
    showBorder: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(radius)
    var m = modifier
        .fillMaxWidth()
        .clip(shape)
        .background(bg)
    if (showBorder) m = m.border(1.dp, LineC, shape)
    if (onClick != null) m = m.clickable(onClick = onClick)
    Column(modifier = m.padding(padding), content = content)
}

// ---------------- 图标 / 徽章 ----------------

@Composable
fun EmojiBadge(emoji: String, colorArgb: Long, size: Dp = 44.dp, solid: Boolean = false) {
    val c = colorArgb.toComposeColor()
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.32f))
            .background(if (solid) c else c.copy(alpha = 0.20f)),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = emoji, fontSize = (size.value * 0.48f).sp)
    }
}

@Composable
fun CircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 46.dp,
    bg: Color = Surface2C,
    tint: Color = TextMainC,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(bg)
            .border(1.dp, LineC, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(size * 0.46f))
    }
}

// ---------------- 文字 / 金额 ----------------

/** 大号金额：整数部分大、小数部分小，类似参考 App 的 ¥10,224.13 排版 */
@Composable
fun SplitAmount(
    cents: Long,
    color: Color = TextMainC,
    prefix: String = "",
    intSize: TextUnit = 34.sp,
    modifier: Modifier = Modifier,
) {
    val sign = if (cents < 0) "-" else prefix
    val a = abs(cents)
    val yuan = String.format(java.util.Locale.US, "%,d", a / 100)
    val frac = String.format(java.util.Locale.US, "%02d", a % 100)
    Row(modifier = modifier, verticalAlignment = Alignment.Bottom) {
        Text(
            text = "$sign¥$yuan",
            color = color,
            fontSize = intSize,
            fontWeight = FontWeight.Bold,
            lineHeight = intSize * 1.08f,
        )
        Text(
            text = ".$frac",
            color = color,
            fontSize = (intSize.value * 0.60f).sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = (intSize.value * 0.10f).dp),
        )
    }
}

@Composable
fun PageTitle(
    title: String,
    subtitle: String? = null,
    trailing: @Composable (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = TextMainC, fontSize = 32.sp, fontWeight = FontWeight.Bold)
            if (subtitle != null) {
                Spacer(Modifier.height(2.dp))
                Text(subtitle, color = TextDimC, fontSize = 14.sp)
            }
        }
        if (trailing != null) trailing()
    }
}

@Composable
fun BackHeader(title: String, onBack: () -> Unit, trailing: @Composable (() -> Unit)? = null) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircleIconButton(
            icon = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = "返回",
            onClick = onBack,
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = title,
            color = TextMainC,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
        )
        if (trailing != null) trailing()
    }
}

// ---------------- 胶囊分段选择 ----------------

@Composable
fun <T> PillTabs(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(Surface2C)
            .border(1.dp, LineC, CircleShape)
            .padding(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEach { (value, label) ->
            val sel = value == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(38.dp)
                    .clip(CircleShape)
                    .background(if (sel) PillSelectedBgC else Color.Transparent)
                    .clickable { if (!sel) onSelect(value) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    color = if (sel) PillSelectedTextC else TextDimC,
                    fontSize = 14.sp,
                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                )
            }
        }
    }
}

// ---------------- 预算横幅（带斜纹底） ----------------

@Composable
fun BudgetBanner(
    spentCents: Long,
    budgetCents: Long,
    modifier: Modifier = Modifier,
) {
    val ratio = if (budgetCents > 0) (spentCents.toFloat() / budgetCents.toFloat()).coerceIn(0f, 1f) else 0f
    val over = spentCents > budgetCents && budgetCents > 0
    val remain = budgetCents - spentCents
    val pctTenth = if (budgetCents > 0) spentCents * 1000 / budgetCents else 0L
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(68.dp)
            .clip(shape)
            .background(BannerBgC),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // 斜纹底纹：预算横幅始终用深色底板配白字，纹路保持浅色
            val step = 9.dp.toPx()
            val hatch = WhiteC.copy(alpha = 0.07f)
            var x = -size.height
            while (x < size.width) {
                drawLine(hatch, Offset(x, size.height), Offset(x + size.height, 0f), strokeWidth = 2.dp.toPx())
                x += step
            }
            // 已花部分
            val w = size.width * ratio
            if (w > 0f) {
                val r = 20.dp.toPx()
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        if (over) listOf(OverStartC, OverEndC)
                        else listOf(BarStartC, BarEndC)
                    ),
                    size = Size(w.coerceAtLeast(r), size.height),
                    cornerRadius = CornerRadius(r, r),
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text("已花 ${formatPercentTenth(pctTenth)}", color = WhiteC.copy(alpha = 0.85f), fontSize = 12.sp)
                Spacer(Modifier.height(2.dp))
                Text(formatMoney(spentCents), color = WhiteC, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.End) {
                Text(if (remain >= 0) "预算还剩" else "已超支", color = WhiteC.copy(alpha = 0.85f), fontSize = 12.sp)
                Spacer(Modifier.height(2.dp))
                Text(
                    formatMoney(if (remain >= 0) remain else -remain),
                    color = if (remain >= 0) WhiteC else Color(0xFFFFD4D4),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

// ---------------- 流水行 ----------------

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TxnRow(
    txn: Txn,
    data: AppData,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    maskAmount: Boolean = false,
) {
    val isTransfer = txn.type == TxnType.TRANSFER
    val emoji = if (isTransfer) "🔁" else data.categoryEmoji(txn.categoryId)
    val color = if (isTransfer) 0xFF38BDF8L else data.categoryColor(txn.categoryId)
    val title = if (isTransfer) {
        "${data.accountName(txn.accountId)} → ${data.accountName(txn.toAccountId)}"
    } else {
        data.categoryName(txn.categoryId)
    }
    val note = txn.note.trim()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        EmojiBadge(emoji = emoji, colorArgb = color, size = 44.dp)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = TextMainC,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            // 流水行只显示备注：不显示时间、支付账户 / 标签；没有备注时不占位
            if (note.isNotEmpty()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = note,
                    color = TextDimC,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        val amount = when (txn.type) {
            TxnType.EXPENSE -> "-" + formatMoney(txn.amountCents)
            TxnType.INCOME -> "+" + formatMoney(txn.amountCents)
            TxnType.TRANSFER -> formatMoney(txn.amountCents)
        }
        Text(
            text = if (maskAmount) "¥ ••••" else amount,
            color = when (txn.type) {
                TxnType.EXPENSE -> TextMainC
                TxnType.INCOME -> GreenC
                TxnType.TRANSFER -> Color(0xFF7DD3FC)
            },
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

/** 「隐藏总金额」开启时用于遮挡首页金额 */
@Composable
fun MaskedAmount(intSize: TextUnit = 34.sp, color: Color = TextMainC, modifier: Modifier = Modifier) {
    Text(
        text = "¥ •••••",
        color = color,
        fontSize = intSize,
        fontWeight = FontWeight.Bold,
        modifier = modifier,
    )
}

@Composable
fun EmptyHint(text: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 34.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Surface2C),
            contentAlignment = Alignment.Center,
        ) {
            Text("🗒️", fontSize = 28.sp)
        }
        Spacer(Modifier.height(12.dp))
        Text(text, color = TextDimC, fontSize = 14.sp)
    }
}

// ---------------- 按钮 / 表单 / 颜色选择 ----------------

@Composable
fun QButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    bg: Color = PrimaryC,
    fg: Color = OnPrimaryC,
    enabled: Boolean = true,
    height: Dp = 48.dp,
    fontSize: TextUnit = 15.sp,
) {
    Box(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(16.dp))
            .background(if (enabled) bg else Surface3C)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = if (enabled) fg else TextFaintC, fontSize = fontSize, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun InfoRow(label: String, value: String, valueColor: Color = TextMainC) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = TextDimC, fontSize = 14.sp, modifier = Modifier.width(84.dp))
        Text(value, color = valueColor, fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
    }
}

@Composable
fun QTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    singleLine: Boolean = true,
    keyboardType: KeyboardType = KeyboardType.Text,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        placeholder = { Text(placeholder, color = TextFaintC, fontSize = 14.sp) },
        singleLine = singleLine,
        textStyle = TextStyle(color = TextMainC, fontSize = 15.sp),
        shape = RoundedCornerShape(16.dp),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = PrimaryC,
            unfocusedBorderColor = LineC,
            cursorColor = PrimaryC,
            focusedContainerColor = Surface2C,
            unfocusedContainerColor = Surface2C,
        ),
    )
}

@Composable
fun ColorPicker(selected: Long, onSelect: (Long) -> Unit, colors: List<Long>) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        colors.take(8).forEach { c ->
            val isSel = c == selected
            Box(
                modifier = Modifier
                    .size(if (isSel) 30.dp else 26.dp)
                    .clip(CircleShape)
                    .background(c.toComposeColor())
                    .clickable { onSelect(c) },
                contentAlignment = Alignment.Center,
            ) {
                if (isSel) Text("✓", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/** 虚线分割线 */
@Composable
fun DashedDivider(modifier: Modifier = Modifier, color: Color = Color.White.copy(alpha = 0.14f)) {
    Canvas(modifier = modifier.fillMaxWidth().height(1.dp)) {
        drawLine(
            color = color,
            start = Offset(0f, 0.5f),
            end = Offset(size.width, 0.5f),
            strokeWidth = 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 6.dp.toPx())),
        )
    }
}