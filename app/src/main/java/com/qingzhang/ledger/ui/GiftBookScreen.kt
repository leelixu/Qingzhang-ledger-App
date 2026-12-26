package com.qingzhang.ledger.ui

import android.app.DatePickerDialog
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.qingzhang.ledger.AppViewModel
import com.qingzhang.ledger.data.GiftDirection
import com.qingzhang.ledger.data.GiftRecord
import com.qingzhang.ledger.data.newId
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlin.math.abs

private enum class GiftFilter(val label: String) { ALL("全部"), OUT("送出"), IN("收到") }

private data class GiftEditorRequest(
    val record: GiftRecord? = null,
    val direction: GiftDirection = GiftDirection.OUT,
    val personName: String = "",
)

private data class PersonSummary(
    val name: String,
    val records: List<GiftRecord>,
    val outCents: Long,
    val inCents: Long,
    val outCount: Int,
    val inCount: Int,
    val lastRecord: GiftRecord?,
) {
    val netCents: Long get() = inCents - outCents
}

@Composable
fun GiftBookScreen(vm: AppViewModel, onBack: () -> Unit) {
    val data by vm.data.collectAsState()
    val ctx = LocalContext.current
    var selectedPerson by rememberSaveable { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(GiftFilter.ALL) }
    var editorRequest by remember { mutableStateOf<GiftEditorRequest?>(null) }

    val person = selectedPerson
    if (person != null && data.giftRecords.any { it.personName == person }) {
        BackHandler { selectedPerson = null }
        GiftPersonDetail(
            personName = person,
            vm = vm,
            onBackToList = { selectedPerson = null },
            onNewRecord = { direction ->
                editorRequest = GiftEditorRequest(
                    record = null,
                    direction = direction,
                    personName = person,
                )
            },
            onEditRecord = { record ->
                editorRequest = GiftEditorRequest(
                    record = record,
                    direction = record.direction,
                    personName = record.personName,
                )
            },
        )
    } else {
        if (person != null) selectedPerson = null
        val summaries = remember(data.giftRecords) {
            data.giftRecords
                .groupBy { it.personName.trim() }
                .filterKeys { it.isNotEmpty() }
                .map { (name, list) ->
                    val sorted = list.sortedWith(compareByDescending<GiftRecord> { it.dateMillis }.thenByDescending { it.createdAt })
                    val outList = list.filter { it.direction == GiftDirection.OUT }
                    val inList = list.filter { it.direction == GiftDirection.IN }
                    PersonSummary(
                        name = name,
                        records = sorted,
                        outCents = outList.sumOf { it.amountCents },
                        inCents = inList.sumOf { it.amountCents },
                        outCount = outList.size,
                        inCount = inList.size,
                        lastRecord = sorted.firstOrNull(),
                    )
                }
                .sortedWith(compareByDescending<PersonSummary> { it.lastRecord?.dateMillis ?: 0L }.thenBy { it.name })
        }
        val visibleSummaries = summaries.filter { s ->
            val matchFilter = when (filter) {
                GiftFilter.ALL -> true
                GiftFilter.OUT -> s.outCount > 0
                GiftFilter.IN -> s.inCount > 0
            }
            val q = query.trim()
            val matchQuery = q.isEmpty() || s.name.contains(q, ignoreCase = true) ||
                s.records.any { it.occasion.contains(q, ignoreCase = true) || it.note.contains(q, ignoreCase = true) }
            matchFilter && matchQuery
        }
        val totalOut = data.giftRecords.filter { it.direction == GiftDirection.OUT }.sumOf { it.amountCents }
        val totalIn = data.giftRecords.filter { it.direction == GiftDirection.IN }.sumOf { it.amountCents }

        LazyColumn(
            modifier = Modifier.fillMaxSize().background(Bg),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                BackHeader(
                    title = "人情簿",
                    onBack = onBack,
                    trailing = {
                        Text(
                            "+ 记一笔",
                            color = PrimaryC,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(PrimaryC.copy(alpha = 0.12f))
                                .clickable { editorRequest = GiftEditorRequest(direction = GiftDirection.OUT) }
                                .padding(horizontal = 11.dp, vertical = 6.dp),
                        )
                    },
                )
            }

            item {
                QCard(
                    padding = 16.dp,
                    bg = SurfaceC,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("往来总览", color = TextMainC, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Text(
                            "${summaries.size} 人 · ${data.giftRecords.size} 笔",
                            color = TextDimC,
                            fontSize = 12.sp,
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("我送出（支出）", color = TextDimC, fontSize = 12.sp)
                            Spacer(Modifier.height(4.dp))
                            GiftMoneyText(totalOut, data.hideAmounts, RedC, 18.sp)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("我收到（收入）", color = TextDimC, fontSize = 12.sp)
                            Spacer(Modifier.height(4.dp))
                            GiftMoneyText(totalIn, data.hideAmounts, GreenC, 18.sp)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Surface2C)
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(netSummaryLabel(totalIn - totalOut), color = TextDimC, fontSize = 12.sp, modifier = Modifier.weight(1f))
                        if (data.giftRecords.isNotEmpty()) {
                            if (data.hideAmounts) {
                                Text("¥•••••", color = TextMainC, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            } else {
                                Text(
                                    absNetMoney(totalIn - totalOut),
                                    color = when {
                                        totalIn - totalOut > 0L -> GreenC
                                        totalIn - totalOut < 0L -> RedC
                                        else -> TextMainC
                                    },
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        QuickDirectionTile(
                            title = "＋ 记送出",
                            subtitle = "我送出的礼",
                            accent = RedC,
                            modifier = Modifier.weight(1f),
                            onClick = { editorRequest = GiftEditorRequest(direction = GiftDirection.OUT) },
                        )
                        QuickDirectionTile(
                            title = "＋ 记收到",
                            subtitle = "我收到的礼",
                            accent = GreenC,
                            modifier = Modifier.weight(1f),
                            onClick = { editorRequest = GiftEditorRequest(direction = GiftDirection.IN) },
                        )
                    }
                }
            }

            item {
                QTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = "按姓名、事由或备注查询",
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                PillTabs(
                    options = listOf(
                        GiftFilter.ALL to "全部往来",
                        GiftFilter.OUT to "有送出",
                        GiftFilter.IN to "有收到",
                    ),
                    selected = filter,
                    onSelect = { filter = it },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            item {
                Text(
                    if (query.isNotBlank() || filter != GiftFilter.ALL) {
                        "筛选结果 · ${visibleSummaries.size} 人（点卡片查看个人全部记录）"
                    } else {
                        "按人查看往来（按最近往来排序）"
                    },
                    color = TextDimC,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(start = 2.dp, top = 2.dp),
                )
            }

            if (visibleSummaries.isEmpty()) {
                item {
                    QCard(padding = 18.dp) {
                        EmptyHint(
                            text = when {
                                data.giftRecords.isEmpty() -> "还没有人情往来记录\n点上方「记送出」或「记收到」开始记录"
                                query.isNotBlank() -> "没有找到匹配「${query.trim()}」的亲友或记录"
                                else -> "当前筛选条件下暂无记录"
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            } else {
                items(items = visibleSummaries, key = { it.name }) { summary ->
                    QCard(
                        onClick = { selectedPerson = summary.name },
                        padding = 14.dp,
                        radius = 20.dp,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(PrimaryC.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    summary.name.take(1),
                                    color = PrimaryC,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    summary.name,
                                    color = TextMainC,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    "送 ${summary.outCount} 笔 · 收 ${summary.inCount} 笔",
                                    color = TextDimC,
                                    fontSize = 12.sp,
                                )
                                summary.lastRecord?.let { last ->
                                    Text(
                                        "最近：${last.occasion} · ${formatGiftDate(last.dateMillis)}",
                                        color = TextFaintC,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Column(horizontalAlignment = Alignment.End) {
                                if (summary.records.isNotEmpty()) {
                                    if (data.hideAmounts) {
                                        Text("¥•••••", color = TextMainC, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                    } else {
                                        Text(
                                            netPersonLine(summary.netCents),
                                            color = when {
                                                summary.netCents > 0L -> GreenC
                                                summary.netCents < 0L -> RedC
                                                else -> TextMainC
                                            },
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                        )
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text("查看明细 ›", color = PrimaryC, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    "提示：人情簿记录默认保存在本机，不会影响日常账户余额；如需计入月账单，可在新增/编辑时开启「同时记入日常流水」。JSON 备份与导入会自动包含人情簿。",
                    color = TextFaintC,
                    fontSize = 11.sp,
                    lineHeight = 17.sp,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                )
            }
        }
    }

    val request = editorRequest
    if (request != null) {
        key(request) {
            GiftEditorDialog(
                request = request,
                vm = vm,
                onDismiss = { editorRequest = null },
                onSaved = { msg ->
                    editorRequest = null
                    Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
                },
            )
        }
    }
}

@Composable
private fun GiftPersonDetail(
    personName: String,
    vm: AppViewModel,
    onBackToList: () -> Unit,
    onNewRecord: (GiftDirection) -> Unit,
    onEditRecord: (GiftRecord) -> Unit,
) {
    val data by vm.data.collectAsState()
    val personRecords = remember(data.giftRecords, personName) {
        data.giftRecords.filter { it.personName == personName }
            .sortedWith(compareByDescending<GiftRecord> { it.dateMillis }.thenByDescending { it.createdAt })
    }
    var filter by rememberSaveable(personName) { mutableStateOf(GiftFilter.ALL) }
    var yearFilter by rememberSaveable(personName) { mutableStateOf("ALL") }
    var detailQuery by rememberSaveable(personName) { mutableStateOf("") }

    val years = remember(personRecords) {
        personRecords.map { it.dateMillis.toLocalDate().year }.distinct().sortedDescending().map { it.toString() }
    }
    val outCents = personRecords.filter { it.direction == GiftDirection.OUT }.sumOf { it.amountCents }
    val inCents = personRecords.filter { it.direction == GiftDirection.IN }.sumOf { it.amountCents }
    val outCount = personRecords.count { it.direction == GiftDirection.OUT }
    val inCount = personRecords.count { it.direction == GiftDirection.IN }
    val shownRecords = personRecords.filter { r ->
        val matchType = when (filter) {
            GiftFilter.ALL -> true
            GiftFilter.OUT -> r.direction == GiftDirection.OUT
            GiftFilter.IN -> r.direction == GiftDirection.IN
        }
        val matchYear = yearFilter == "ALL" || r.dateMillis.toLocalDate().year.toString() == yearFilter
        val q = detailQuery.trim()
        val matchQuery = q.isEmpty() || r.occasion.contains(q, ignoreCase = true) || r.note.contains(q, ignoreCase = true)
        matchType && matchYear && matchQuery
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Bg),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            BackHeader(title = personName, onBack = onBackToList)
        }
        item {
            QCard(padding = 16.dp) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("我送出（支出）", color = TextDimC, fontSize = 12.sp)
                        Spacer(Modifier.height(4.dp))
                        GiftMoneyText(outCents, data.hideAmounts, RedC, 20.sp)
                        Text("$outCount 笔", color = TextFaintC, fontSize = 11.sp)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("我收到（收入）", color = TextDimC, fontSize = 12.sp)
                        Spacer(Modifier.height(4.dp))
                        GiftMoneyText(inCents, data.hideAmounts, GreenC, 20.sp)
                        Text("$inCount 笔", color = TextFaintC, fontSize = 11.sp)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Surface2C)
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(netSummaryLabel(inCents - outCents), color = TextDimC, fontSize = 12.sp, modifier = Modifier.weight(1f))
                    if (personRecords.isNotEmpty()) {
                        if (data.hideAmounts) {
                            Text("¥•••••", color = TextMainC, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        } else {
                            Text(
                                absNetMoney(inCents - outCents),
                                color = when {
                                    inCents - outCents > 0L -> GreenC
                                    inCents - outCents < 0L -> RedC
                                    else -> TextMainC
                                },
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickDirectionTile(
                        title = "＋ 记送出",
                        subtitle = "给TA送份礼",
                        accent = RedC,
                        modifier = Modifier.weight(1f),
                        onClick = { onNewRecord(GiftDirection.OUT) },
                    )
                    QuickDirectionTile(
                        title = "＋ 记收到",
                        subtitle = "收下TA的心意",
                        accent = GreenC,
                        modifier = Modifier.weight(1f),
                        onClick = { onNewRecord(GiftDirection.IN) },
                    )
                }
            }
        }

        item {
            QTextField(
                value = detailQuery,
                onValueChange = { detailQuery = it },
                placeholder = "在${personName}的记录里搜事由或备注",
            )
            if (years.size > 1) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SmallChip(text = "全部年份", selected = yearFilter == "ALL") { yearFilter = "ALL" }
                    years.forEach { y ->
                        SmallChip(text = "${y}年", selected = yearFilter == y) { yearFilter = y }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            PillTabs(
                options = listOf(GiftFilter.ALL to "全部 ${personRecords.size}", GiftFilter.OUT to "送出 $outCount", GiftFilter.IN to "收到 $inCount"),
                selected = filter,
                onSelect = { filter = it },
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (shownRecords.isEmpty()) {
            item {
                QCard(padding = 18.dp) {
                    EmptyHint(
                        text = if (personRecords.isEmpty()) "还没有${personName}的往来记录\n点上方按钮记下第一笔"
                        else "当前筛选条件下没有记录",
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        } else {
            items(items = shownRecords, key = { it.id }) { record ->
                val isOut = record.direction == GiftDirection.OUT
                val accent = if (isOut) RedC else GreenC
                QCard(onClick = { onEditRecord(record) }, padding = 14.dp, radius = 20.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(7.dp))
                                .background(accent.copy(alpha = 0.15f))
                                .padding(horizontal = 7.dp, vertical = 3.dp),
                        ) {
                            Text(if (isOut) "送出" else "收到", color = accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            record.occasion,
                            color = TextMainC,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        if (data.hideAmounts) {
                            Text("¥•••••", color = accent, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        } else {
                            Text(
                                "${if (isOut) "-" else "+"}${formatMoney(record.amountCents)}",
                                color = accent,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(formatGiftDateCn(record.dateMillis), color = TextDimC, fontSize = 12.sp, modifier = Modifier.weight(1f))
                        if (record.linkedTxnId != null && data.txns.any { it.id == record.linkedTxnId }) {
                            Text(
                                "已记日常流水",
                                color = PrimaryC,
                                fontSize = 10.sp,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(PrimaryC.copy(alpha = 0.10f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                        Text("编辑 ›", color = TextFaintC, fontSize = 12.sp)
                    }
                    if (record.note.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(record.note, color = TextDimC, fontSize = 13.sp, lineHeight = 19.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun GiftEditorDialog(
    request: GiftEditorRequest,
    vm: AppViewModel,
    onDismiss: () -> Unit,
    onSaved: (String) -> Unit,
) {
    val data by vm.data.collectAsState()
    val ctx = LocalContext.current
    val existing = request.record
    val linkedTxn = remember(data.txns, existing?.linkedTxnId) {
        existing?.linkedTxnId?.let { id -> data.txns.firstOrNull { it.id == id } }
    }
    var direction by remember { mutableStateOf(existing?.direction ?: request.direction) }
    var person by remember { mutableStateOf(existing?.personName ?: request.personName) }
    var amountText by remember { mutableStateOf(existing?.let { formatYuanPlain(it.amountCents) } ?: "") }
    var occasion by remember { mutableStateOf(existing?.occasion ?: "") }
    var note by remember { mutableStateOf(existing?.note ?: "") }
    var dateMillis by remember { mutableStateOf(existing?.dateMillis ?: defaultGiftDateMillis()) }
    var syncToLedger by remember { mutableStateOf(linkedTxn != null) }
    var selectedAccountId by remember {
        mutableStateOf(
            (linkedTxn?.accountId ?: data.accounts.firstOrNull()?.id).orEmpty(),
        )
    }
    var confirmDelete by remember { mutableStateOf(false) }

    val presetOccasions = listOf("结婚", "生日", "满月", "乔迁", "春节", "探病", "升学", "白事", "红包", "其他")

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .imePadding(),
            shape = RoundedCornerShape(26.dp),
            color = SurfaceC,
            border = androidx.compose.foundation.BorderStroke(1.dp, LineC),
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (existing == null) "记一笔人情往来" else "编辑人情往来",
                        color = TextMainC,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        "关闭",
                        color = TextDimC,
                        fontSize = 13.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onDismiss)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
                Spacer(Modifier.height(12.dp))
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                ) {
                PillTabs(
                    options = listOf(GiftDirection.OUT to "我送出的（支出）", GiftDirection.IN to "我收到的（收入）"),
                    selected = direction,
                    onSelect = { direction = it },
                    modifier = Modifier.fillMaxWidth(),
                )

                GiftFieldLabel("对方姓名")
                QTextField(value = person, onValueChange = { person = it }, placeholder = "输入姓名，例如：张伟")

                GiftFieldLabel("金额（元）")
                QTextField(
                    value = amountText,
                    onValueChange = { v -> amountText = v.filter { ch -> ch.isDigit() || ch == '.' } },
                    placeholder = "0.00",
                    keyboardType = KeyboardType.Decimal,
                )

                GiftFieldLabel("往来事由")
                QTextField(value = occasion, onValueChange = { occasion = it }, placeholder = "结婚 / 生日 / 春节等")
                Spacer(Modifier.height(7.dp))
                presetOccasions.chunked(5).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        rowItems.forEach { item ->
                            val selected = occasion.trim() == item
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) PrimaryC else Surface2C)
                                    .clickable { occasion = item }
                                    .padding(vertical = 7.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    item,
                                    color = if (selected) OnPrimaryC else TextDimC,
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                )
                            }
                        }
                    }
                }

                GiftFieldLabel("日期")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Surface2C)
                        .clickable {
                            val d = dateMillis.toLocalDate()
                            DatePickerDialog(
                                ctx,
                                { _, year, month, day ->
                                    val t = dateMillis.toLocalDateTime().toLocalTime().withSecond(0).withNano(0)
                                    dateMillis = LocalDate.of(year, month + 1, day).atTime(t).toMillis()
                                },
                                d.year,
                                d.monthValue - 1,
                                d.dayOfMonth,
                            ).show()
                        }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(formatGiftDateCn(dateMillis), color = TextMainC, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    Text("修改日期 ›", color = PrimaryC, fontSize = 13.sp)
                }

                GiftFieldLabel("备注（可选）")
                QTextField(value = note, onValueChange = { note = it }, placeholder = "例如：参加婚礼随礼 / 对方回礼")

                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Surface2C)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("同时记入日常流水", color = TextMainC, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            if (syncToLedger) "同步账户余额与月账单，并打上「人情簿」标签"
                            else "仅记录在人情簿中，不影响账户余额",
                            color = TextDimC,
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                        )
                    }
                    Switch(
                        checked = syncToLedger,
                        onCheckedChange = { syncToLedger = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = SurfaceC,
                            checkedTrackColor = PrimaryC,
                            uncheckedThumbColor = TextDimC,
                            uncheckedTrackColor = Surface3C,
                            uncheckedBorderColor = LineC,
                        ),
                    )
                }
                if (!syncToLedger && linkedTxn != null) {
                    Spacer(Modifier.height(5.dp))
                    Text("提示：保存后，原先关联的日常流水会移入回收站（30 天内可恢复）。", color = RedC, fontSize = 11.sp)
                }
                if (syncToLedger) {
                    Spacer(Modifier.height(10.dp))
                    Text("记账账户", color = TextDimC, fontSize = 12.sp)
                    Spacer(Modifier.height(6.dp))
                    if (data.accounts.isEmpty()) {
                        Text("暂无账户，可关闭上方开关或先到资产管家添加账户", color = RedC, fontSize = 12.sp)
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            data.accounts.forEach { acc ->
                                SmallChip(
                                    text = "${acc.name} · ${acc.kind}",
                                    selected = selectedAccountId == acc.id,
                                ) { selectedAccountId = acc.id }
                            }
                        }
                    }
                }
                }

                if (confirmDelete) {
                    Spacer(Modifier.height(12.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(RedC.copy(alpha = 0.10f))
                            .padding(12.dp),
                    ) {
                        Text(
                            if (linkedTxn != null)
                                "确定删除这条人情记录吗？关联的日常流水也会移入回收站（30 天内可恢复）。"
                            else
                                "确定删除这条人情记录吗？",
                            color = RedC,
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            QButton(
                                text = "再想想",
                                onClick = { confirmDelete = false },
                                modifier = Modifier.weight(1f),
                                bg = Surface3C,
                                fg = TextMainC,
                                height = 40.dp,
                            )
                            QButton(
                                text = "确认删除",
                                onClick = {
                                    if (existing != null) vm.deleteGiftRecord(existing.id)
                                    confirmDelete = false
                                    onSaved("已删除往来记录")
                                },
                                modifier = Modifier.weight(1f),
                                bg = RedC,
                                fg = Color.White,
                                height = 40.dp,
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (existing != null) {
                        Text(
                            "删除",
                            color = RedC,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { confirmDelete = true }
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                        )
                    }
                    QButton(
                        text = "保存",
                        onClick = {
                            val cents = parseYuanToCents(amountText)
                            if (person.trim().isEmpty()) {
                                Toast.makeText(ctx, "请填写对方姓名", Toast.LENGTH_SHORT).show()
                                return@QButton
                            }
                            if (cents == null || cents <= 0L) {
                                Toast.makeText(ctx, "请输入大于 0 的有效金额", Toast.LENGTH_SHORT).show()
                                return@QButton
                            }
                            val gift = GiftRecord(
                                id = existing?.id ?: newId(),
                                personName = person.trim(),
                                direction = direction,
                                amountCents = cents,
                                occasion = occasion.trim().ifEmpty { "红包" },
                                dateMillis = dateMillis,
                                note = note.trim(),
                                linkedTxnId = existing?.linkedTxnId,
                                createdAt = existing?.createdAt ?: System.currentTimeMillis(),
                            )
                            val error = vm.saveGiftRecord(gift, syncToLedger, selectedAccountId.ifBlank { null })
                            if (error != null) {
                                Toast.makeText(ctx, error, Toast.LENGTH_SHORT).show()
                            } else {
                                onSaved("已保存人情往来")
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

private fun defaultGiftDateMillis(): Long {
    val now = LocalTime.now().withSecond(0).withNano(0)
    return LocalDate.now().atTime(now).toMillis()
}

private fun formatGiftDate(millis: Long): String =
    millis.toLocalDate().format(DateTimeFormatter.ofPattern("yyyy.MM.dd"))

private fun formatGiftDateCn(millis: Long): String =
    millis.toLocalDate().format(DateTimeFormatter.ofPattern("yyyy年MM月dd日"))

private fun netSummaryLabel(net: Long): String = when {
    net > 0L -> "收大于送 · 净收"
    net < 0L -> "送大于收 · 净送"
    else -> "送与收相抵"
}

private fun netPersonLine(net: Long): String = when {
    net > 0L -> "净收 ${formatMoney(net)}"
    net < 0L -> "净送 ${formatMoney(abs(net))}"
    else -> "已相抵"
}

private fun absNetMoney(net: Long): String = formatMoney(abs(net))

@Composable
private fun GiftMoneyText(cents: Long, hidden: Boolean, color: Color, fontSize: TextUnit) {
    if (hidden) {
        Text("¥•••••", color = color, fontSize = fontSize, fontWeight = FontWeight.SemiBold)
    } else {
        Text(formatMoney(cents), color = color, fontSize = fontSize, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun QuickDirectionTile(
    title: String,
    subtitle: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(accent.copy(alpha = 0.11f))
            .border(1.dp, accent.copy(alpha = 0.28f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp),
    ) {
        Text(title, color = accent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(2.dp))
        Text(subtitle, color = TextDimC, fontSize = 11.sp)
    }
}

@Composable
private fun SmallChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) PrimaryC else Surface2C)
            .border(1.dp, if (selected) PrimaryC else LineC, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            color = if (selected) OnPrimaryC else TextDimC,
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun GiftFieldLabel(text: String) {
    Text(text, color = TextDimC, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp, bottom = 5.dp))
}
