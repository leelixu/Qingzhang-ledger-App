package com.qingzhang.ledger

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.qingzhang.ledger.data.Account
import com.qingzhang.ledger.data.AppData
import com.qingzhang.ledger.data.AppTheme
import com.qingzhang.ledger.data.Category
import com.qingzhang.ledger.data.GiftDirection
import com.qingzhang.ledger.data.GiftRecord
import com.qingzhang.ledger.data.LedgerStore
import com.qingzhang.ledger.data.newId
import com.qingzhang.ledger.data.SeedData
import com.qingzhang.ledger.data.TrashEntry
import com.qingzhang.ledger.data.Txn
import com.qingzhang.ledger.data.TxnType
import com.qingzhang.ledger.data.accountName
import com.qingzhang.ledger.data.categoryName
import com.qingzhang.ledger.ui.applyAppTheme
import com.qingzhang.ledger.widget.QuickRecordWidgetProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val store = LedgerStore(application)
    private val _data = MutableStateFlow(purgeExpired(store.load()))
    val data: StateFlow<AppData> = _data.asStateFlow()

    /** 启动加载本地 ledger.json 时是否发生了解析异常（用于更新后安全提示，不自动覆盖） */
    val ledgerLoadFailed: Boolean get() = store.lastLoadFailed

    init {
        // 启动时把已保存的配色同步到全局取色器，避免先闪一帧默认配色
        applyAppTheme(_data.value.theme)
    }

    private fun purgeExpired(d: AppData): AppData {
        val cutoff = System.currentTimeMillis() - TRASH_KEEP_MS
        val kept = d.trash.filter { it.deletedAt >= cutoff }
        return if (kept.size == d.trash.size) d else d.copy(trash = kept)
    }

    private fun commit(newData: AppData) {
        _data.value = purgeExpired(newData)
        store.save(_data.value)
        // 桌面小组件「今日 N 笔」与配色跟随账本变化即时刷新
        QuickRecordWidgetProvider.updateAll(getApplication(), _data.value)
    }

    // ---------- 流水 ----------
    fun addTxn(txn: Txn) = commit(_data.value.copy(txns = _data.value.txns + txn))

    fun updateTxn(txn: Txn) = commit(
        _data.value.copy(txns = _data.value.txns.map { if (it.id == txn.id) txn else it })
    )

    /** 删除 = 移入回收站（保留 30 天，可恢复） */
    fun deleteTxn(id: String) {
        val d = _data.value
        val t = d.txns.firstOrNull { it.id == id } ?: return
        commit(
            d.copy(
                txns = d.txns.filterNot { it.id == id },
                trash = d.trash + TrashEntry(t, System.currentTimeMillis()),
            )
        )
    }

    // ---------- 回收站 / 数据恢复 ----------
    fun restoreTxn(id: String) {
        val d = _data.value
        val entry = d.trash.firstOrNull { it.txn.id == id } ?: return
        commit(
            d.copy(
                trash = d.trash.filterNot { it.txn.id == id },
                txns = if (d.txns.any { it.id == id }) d.txns else d.txns + entry.txn,
            )
        )
    }

    fun deleteTrashForever(id: String) = commit(
        _data.value.copy(trash = _data.value.trash.filterNot { it.txn.id == id })
    )

    fun emptyTrash() = commit(_data.value.copy(trash = emptyList()))

    // ---------- 账户 ----------
    fun addAccount(account: Account) = commit(_data.value.copy(accounts = _data.value.accounts + account))

    fun updateAccount(account: Account) = commit(
        _data.value.copy(accounts = _data.value.accounts.map { if (it.id == account.id) account else it })
    )

    fun deleteAccount(id: String) {
        val d = _data.value
        commit(
            d.copy(
                accounts = d.accounts.filterNot { it.id == id },
                txns = d.txns.filterNot { it.accountId == id || it.toAccountId == id },
            )
        )
    }

    // ---------- 分类 ----------
    fun addCategory(category: Category) = commit(_data.value.copy(categories = _data.value.categories + category))

    fun updateCategory(category: Category) = commit(
        _data.value.copy(categories = _data.value.categories.map { if (it.id == category.id) category else it })
    )

    /** 按给定顺序重排某一类型下的分类；列表顺序即展示顺序（同步到记一笔分类宫格） */
    fun reorderCategories(type: TxnType, orderedIds: List<String>) {
        val d = _data.value
        val current = d.categories.filter { it.type == type }
        val byId = current.associateBy { it.id }
        if (orderedIds.size != current.size) return
        val reordered = orderedIds.mapNotNull { byId[it] }
        if (reordered.size != current.size) return
        val iter = reordered.iterator()
        val merged = d.categories.map { c -> if (c.type == type) iter.next() else c }
        if (merged == d.categories) return
        commit(d.copy(categories = merged))
    }

    /** 把标签补充保存到分类的专属标签列表（去重、保持顺序） */
    fun addCategoryTags(categoryId: String, newTags: List<String>) {
        val d = _data.value
        val c = d.categories.firstOrNull { it.id == categoryId } ?: return
        val missing = newTags.map { it.trim() }
            .filter { it.isNotEmpty() && it !in c.tags }
            .distinct()
        if (missing.isEmpty()) return
        commit(
            d.copy(categories = d.categories.map {
                if (it.id == categoryId) it.copy(tags = c.tags + missing) else it
            })
        )
    }

    /** 把备注补充保存到分类的专属备注历史（去重、保持顺序、分类间互相隔离；重新填写的已删备注会恢复显示） */
    fun addCategoryNotes(categoryId: String, newNotes: List<String>) {
        val d = _data.value
        val c = d.categories.firstOrNull { it.id == categoryId } ?: return
        val trimmed = newNotes.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        val missing = trimmed.filter { it !in c.notes }
        if (missing.isEmpty() && trimmed.none { it in c.hiddenNotes }) return
        val merged = (c.notes + missing).distinct().takeLast(30)
        val hidden = c.hiddenNotes.filter { it !in trimmed }
        commit(
            d.copy(categories = d.categories.map {
                if (it.id == categoryId) it.copy(notes = merged, hiddenNotes = hidden) else it
            })
        )
    }

    /** 长按删除某条分类历史备注：只从历史推荐中移除并记为隐藏，不修改任何已有流水的 note */
    fun deleteCategoryNote(categoryId: String, note: String) {
        val d = _data.value
        val c = d.categories.firstOrNull { it.id == categoryId } ?: return
        val t = note.trim()
        if (t.isEmpty()) return
        val newNotes = c.notes.filterNot { it == t }
        val newHidden = (c.hiddenNotes + t).distinct()
        if (newNotes == c.notes && newHidden == c.hiddenNotes) return
        commit(
            d.copy(categories = d.categories.map {
                if (it.id == categoryId) it.copy(notes = newNotes, hiddenNotes = newHidden) else it
            })
        )
    }

    /** 长按删除某条转账历史备注（只隐藏历史推荐，不改流水） */
    fun deleteTransferNote(note: String) {
        val d = _data.value
        val t = note.trim()
        if (t.isEmpty() || t in d.hiddenTransferNotes) return
        commit(d.copy(hiddenTransferNotes = (d.hiddenTransferNotes + t).distinct()))
    }

    /** 用户主动重新填写此前删过的转账备注时，恢复显示在历史里 */
    fun unhideTransferNote(note: String) {
        val d = _data.value
        val t = note.trim()
        if (t.isEmpty() || t !in d.hiddenTransferNotes) return
        commit(d.copy(hiddenTransferNotes = d.hiddenTransferNotes.filterNot { it == t }))
    }

    fun deleteCategory(id: String) {
        val d = _data.value
        commit(
            d.copy(
                categories = d.categories.filterNot { it.id == id },
                txns = d.txns.map { if (it.categoryId == id) it.copy(categoryId = null) else it },
            )
        )
    }

    /** 数据迁移：把 fromId 分类下的全部流水改到 toId 分类。返回迁移笔数。 */
    fun migrateCategory(fromId: String, toId: String): Int {
        if (fromId == toId) return 0
        val d = _data.value
        var count = 0
        val mapped = d.txns.map {
            if (it.categoryId == fromId) {
                count++
                it.copy(categoryId = toId)
            } else it
        }
        if (count > 0) commit(d.copy(txns = mapped))
        return count
    }

    // ---------- 预算 ----------
    fun setBudget(cents: Long) = commit(_data.value.copy(monthlyBudgetCents = cents.coerceAtLeast(0L)))

    // ---------- 人情簿 ----------
    /**
     * 保存（新增或更新）一条人情往来。
     * syncToLedger = true 时在同一批次中原子更新关联的日常流水与分类；
     * 已关联流水被取消同步时，将该流水移入回收站而非直接抹掉。
     * 返回 null 表示成功，否则返回错误原因。
     */
    fun saveGiftRecord(input: GiftRecord, syncToLedger: Boolean, accountId: String? = null): String? {
        val person = input.personName.trim()
        if (person.isEmpty()) return "请填写对方姓名"
        if (person.length > 30) return "姓名请控制在 30 个字以内"
        if (input.amountCents <= 0L) return "请输入有效金额"

        val cur = _data.value
        val categories = cur.categories.toMutableList()
        val txns = cur.txns.toMutableList()
        val trash = cur.trash.toMutableList()
        val gifts = cur.giftRecords.toMutableList()
        val oldGift = gifts.firstOrNull { it.id == input.id }
        val existingLinkedTxn = recordLinkedTxnId(input.linkedTxnId, txns)
        var linkedTxnIdOut: String? = null

        if (syncToLedger) {
            val chosenAccount = cur.accounts.firstOrNull { it.id == accountId }?.id
                ?: existingLinkedTxn?.accountId?.takeIf { id -> cur.accounts.any { it.id == id } }
                ?: cur.accounts.firstOrNull()?.id
                ?: return "请先添加一个记账账户，或关闭「同时记入日常流水」"
            val txnType = if (input.direction == GiftDirection.OUT) TxnType.EXPENSE else TxnType.INCOME
            val preferredNames = if (input.direction == GiftDirection.OUT) {
                listOf("人情", "人情往来", "礼金", "红包")
            } else {
                listOf("人情往来", "人情", "礼金", "红包")
            }
            var category = preferredNames.firstNotNullOfOrNull { wanted ->
                categories.firstOrNull { it.type == txnType && it.name == wanted }
            } ?: categories.firstOrNull {
                it.type == txnType && (it.name.contains("人情") || it.name.contains("礼金"))
            }
            if (category == null) {
                category = Category(
                    id = "cat_gift_${System.currentTimeMillis()}",
                    name = "人情往来",
                    type = txnType,
                    emoji = "🧧",
                    colorArgb = if (input.direction == GiftDirection.OUT) 0xFFF43F5E else 0xFF22C55E,
                )
                categories += category
            }

            val txnId = existingLinkedTxn?.id ?: newId()
            val cleanOccasion = input.occasion.trim().ifEmpty { "红包" }
            val cleanNote = input.note.trim()
            val txnNote = listOf(cleanOccasion, cleanNote).filter { it.isNotEmpty() }.joinToString(" · ")
            val keptTags = existingLinkedTxn?.tags.orEmpty().filterNot {
                it == "人情簿" || (oldGift != null && it == oldGift.personName) || it == person
            }
            val newTxn = Txn(
                id = txnId,
                type = txnType,
                amountCents = input.amountCents,
                categoryId = category.id,
                accountId = chosenAccount,
                toAccountId = null,
                timeMillis = input.dateMillis,
                note = txnNote,
                tags = keptTags + listOf("人情簿", person),
            )
            val index = txns.indexOfFirst { it.id == txnId }
            if (index >= 0) txns[index] = newTxn else txns.add(newTxn)
            linkedTxnIdOut = txnId
        } else if (existingLinkedTxn != null) {
            // 从「同步流水」改为「仅记人情簿」：关联流水移入回收站，可在回收站找回
            txns.removeAll { it.id == existingLinkedTxn.id }
            trash += TrashEntry(existingLinkedTxn, System.currentTimeMillis())
        }

        val cleanGift = input.copy(
            id = oldGift?.id ?: input.id.ifBlank { newId() },
            personName = person,
            occasion = input.occasion.trim().ifEmpty { "红包" },
            note = input.note.trim(),
            linkedTxnId = linkedTxnIdOut,
            createdAt = oldGift?.createdAt ?: input.createdAt,
        )
        val giftIndex = gifts.indexOfFirst { it.id == cleanGift.id }
        if (giftIndex >= 0) gifts[giftIndex] = cleanGift else gifts.add(cleanGift)
        commit(cur.copy(categories = categories, txns = txns, trash = trash, giftRecords = gifts))
        return null
    }

    /** 删除人情记录；若有关联的日常流水，同时移入回收站（30 天内可恢复） */
    fun deleteGiftRecord(id: String) {
        val cur = _data.value
        val gift = cur.giftRecords.firstOrNull { it.id == id } ?: return
        val linked = gift.linkedTxnId?.let { lid -> cur.txns.firstOrNull { it.id == lid } }
        commit(
            cur.copy(
                giftRecords = cur.giftRecords.filterNot { it.id == id },
                txns = if (linked != null) cur.txns.filterNot { it.id == linked.id } else cur.txns,
                trash = if (linked != null) cur.trash + TrashEntry(linked, System.currentTimeMillis()) else cur.trash,
            )
        )
    }

    private fun recordLinkedTxnId(id: String?, txns: List<Txn>): Txn? =
        id?.let { lid -> txns.firstOrNull { it.id == lid } }

    // ---------- 示例账本 ----------
    /** 清空示例账本的全部虚构数据，恢复默认账户 / 分类的空白账本，之后即可开始记自己的账 */
    fun clearDemoLedger() {
        val cur = _data.value
        // 清空示例数据时保留外观配色、记账偏好和用户已记录的人情簿数据
        commit(
            SeedData.default().copy(
                theme = cur.theme,
                hideAmounts = cur.hideAmounts,
                defaultType = cur.defaultType,
                // 清空示例流水时，关联到旧示例流水的人情记录解除流水关联但保留记录本身
                giftRecords = cur.giftRecords.map { it.copy(linkedTxnId = null) },
            )
        )
    }

    // ---------- 偏好设置 ----------
    fun setHideAmounts(hide: Boolean) = commit(_data.value.copy(hideAmounts = hide))

    fun setDefaultType(type: TxnType) =
        commit(_data.value.copy(defaultType = if (type == TxnType.INCOME) TxnType.INCOME else TxnType.EXPENSE))

    fun setTheme(theme: AppTheme) {
        if (_data.value.theme == theme) return
        applyAppTheme(theme)
        commit(_data.value.copy(theme = theme))
    }

    // ---------- 导入导出 ----------
    fun exportJson(): String = store.exportJson(_data.value)

    /** 导出 CSV（UTF-8，带表头；金额为元，两位小数） */
    fun exportCsv(): String {
        val d = _data.value
        val sb = StringBuilder()
        sb.append("日期,时间,类型,分类,金额(元),账户,转入账户,备注,标签\r\n")
        val dateFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd")
        val timeFmt = DateTimeFormatter.ofPattern("HH:mm")
        val zone = ZoneId.systemDefault()
        d.txns.sortedBy { it.timeMillis }.forEach { t ->
            val dt = Instant.ofEpochMilli(t.timeMillis).atZone(zone)
            val typeLabel = when (t.type) {
                TxnType.EXPENSE -> "支出"
                TxnType.INCOME -> "收入"
                TxnType.TRANSFER -> "转账"
            }
            val cat = if (t.type == TxnType.TRANSFER) "转账" else d.categoryName(t.categoryId)
            val amount = String.format(Locale.US, "%.2f", t.amountCents / 100.0)
            val row = listOf(
                dateFmt.format(dt),
                timeFmt.format(dt),
                typeLabel,
                cat,
                amount,
                d.accountName(t.accountId),
                t.toAccountId?.let { d.accountName(it) } ?: "",
                t.note,
                t.tags.joinToString(" ") { "#$it" },
            )
            sb.append(row.joinToString(",") { csvCell(it) }).append("\r\n")
        }
        return sb.toString()
    }

    private fun csvCell(s: String): String {
        val needQuote = s.contains(',') || s.contains('"') || s.contains('\n') || s.contains('\r')
        return if (needQuote) "\"" + s.replace("\"", "\"\"") + "\"" else s
    }

    /** 返回 null 表示成功，否则返回错误提示 */
    fun importJson(text: String): String? {
        val parsed = store.parseImport(text) ?: return "文件格式不正确，不是轻账导出的数据"
        store.writeBeforeImportBackup(_data.value)
        // 导入是明确的用户数据来源，导入后不再视为示例账本；外观配色属于本机偏好，保持不变
        commit(parsed.copy(isDemo = false, theme = _data.value.theme))
        return null
    }

    /** 从更新前本地自动备份恢复完整账本（含流水、账户、分类、回收站和人情簿，并恢复当时配色） */
    fun restoreLocalBackup(text: String): String? {
        val parsed = store.parseImport(text) ?: return "备份文件格式不正确，已取消恢复"
        store.writeBeforeImportBackup(_data.value)
        applyAppTheme(parsed.theme)
        commit(parsed.copy(isDemo = false))
        return null
    }

    companion object {
        const val TRASH_DAYS = 30
        private const val TRASH_KEEP_MS = TRASH_DAYS * 24L * 60L * 60L * 1000L
    }
}