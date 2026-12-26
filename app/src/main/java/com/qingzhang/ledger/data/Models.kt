package com.qingzhang.ledger.data

import java.time.YearMonth
import java.time.ZoneId
import java.util.UUID

enum class TxnType { EXPENSE, INCOME, TRANSFER }

/** 人情簿方向：OUT = 我送出的（支出），IN = 我收到的（收入） */
enum class GiftDirection { OUT, IN }

/**
 * 人情往来记录（随 ledger.json 持久化）。
 * linkedTxnId 非空表示该记录选择了「同时记入日常流水」；默认不开启，不影响账户余额与月账单。
 */
data class GiftRecord(
    val id: String,
    val personName: String,
    val direction: GiftDirection,
    val amountCents: Long,
    val occasion: String = "红包",
    val dateMillis: Long,
    val note: String = "",
    val linkedTxnId: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
)

/** 界面配色方案：可在「设置 → 外观配色」中随时切换，随账本配置持久化 */
enum class AppTheme(val label: String, val desc: String) {
    MIDNIGHT("经典蓝紫", "原版深色"),
    WARM_NIGHT("暖夜护眼", "暖棕低蓝光"),
    FOREST("森绿护眼", "墨绿更柔和"),
    GRAPHITE("雾灰低饱和", "中性炭灰"),
    PAPER("素纸浅色", "暖白日光"),
}

data class Account(
    val id: String,
    val name: String,
    val kind: String = "现金",
    val initialCents: Long = 0L,
    val colorArgb: Long = 0xFF5B7CFA,
)

data class Category(
    val id: String,
    val name: String,
    val type: TxnType,
    val emoji: String,
    val colorArgb: Long,
    /** 该分类下可用的标签（分类间互相隔离）；旧数据缺失时按流水标签回填 */
    val tags: List<String> = emptyList(),
    /** 该分类下用过的备注历史（分类间互相隔离）；旧数据缺失时按流水备注与内置备注回填 */
    val notes: List<String> = emptyList(),
    /** 用户长按删除过的历史备注（不再从内置备注 / 历史流水里重新冒出来；不影响已有流水里的备注内容） */
    val hiddenNotes: List<String> = emptyList(),
)

/** 分类内置的快捷备注（餐饮先内置早餐、午餐、晚餐） */
fun builtInCategoryNotes(categoryName: String): List<String> =
    if (categoryName == "餐饮") listOf("早餐", "午餐", "晚餐") else emptyList()

data class Txn(
    val id: String,
    val type: TxnType,
    val amountCents: Long,
    val categoryId: String?,
    val accountId: String,
    val toAccountId: String? = null,
    val timeMillis: Long,
    val note: String = "",
    val tags: List<String> = emptyList(),
)

/** 回收站条目：删除的流水保留 30 天，可恢复或彻底删除 */
data class TrashEntry(
    val txn: Txn,
    val deletedAt: Long,
)

data class AppData(
    val schema: Int = 1,
    val monthlyBudgetCents: Long = 0L,
    val accounts: List<Account> = emptyList(),
    val categories: List<Category> = emptyList(),
    val txns: List<Txn> = emptyList(),
    val hideAmounts: Boolean = false,
    val defaultType: TxnType = TxnType.EXPENSE,
    val trash: List<TrashEntry> = emptyList(),
    /** 转账备注历史里长按删除过的备注（转账没有分类，单独记录） */
    val hiddenTransferNotes: List<String> = emptyList(),
    /** 首次启动时展示的示例账本（虚构数据）；确认清空或导入其他数据后为 false */
    val isDemo: Boolean = false,
    /** 界面配色方案（旧数据 / 旧备份缺省为经典蓝紫） */
    val theme: AppTheme = AppTheme.MIDNIGHT,
    /** 人情簿往来记录（旧数据 / 旧备份缺省为空列表） */
    val giftRecords: List<GiftRecord> = emptyList(),
)

fun newId(): String = UUID.randomUUID().toString()

fun AppData.categoryOf(id: String?): Category? = categories.firstOrNull { it.id == id }

fun AppData.categoryName(id: String?): String = categoryOf(id)?.name ?: "未分类"

fun AppData.categoryEmoji(id: String?): String = categoryOf(id)?.emoji ?: "📝"

fun AppData.categoryColor(id: String?): Long = categoryOf(id)?.colorArgb ?: 0xFF8B93A7

fun AppData.accountName(id: String?): String = accounts.firstOrNull { it.id == id }?.name ?: "未知账户"

fun AppData.accountColor(id: String?): Long = accounts.firstOrNull { it.id == id }?.colorArgb ?: 0xFF8B93A7

/** 账户余额 = 初始余额 + 收入 - 支出 + 转入 - 转出 */
fun AppData.accountBalance(accountId: String): Long {
    val acc = accounts.firstOrNull { it.id == accountId } ?: return 0L
    var balance = acc.initialCents
    for (t in txns) {
        when (t.type) {
            TxnType.INCOME -> if (t.accountId == accountId) balance += t.amountCents
            TxnType.EXPENSE -> if (t.accountId == accountId) balance -= t.amountCents
            TxnType.TRANSFER -> {
                if (t.accountId == accountId) balance -= t.amountCents
                if (t.toAccountId == accountId) balance += t.amountCents
            }
        }
    }
    return balance
}

/** 负债类账户：信用卡 / 负债 */
fun Account.isLiability(): Boolean = kind == "信用卡" || kind == "负债"

/** 全部资产：非负债类账户的余额合计 */
fun AppData.totalAssetsCents(): Long =
    accounts.filter { !it.isLiability() }.sumOf { accountBalance(it.id) }

/** 负债：负债类账户的欠款（正数表示欠款；余额为正时为负） */
fun AppData.totalLiabilitiesCents(): Long =
    accounts.filter { it.isLiability() }.sumOf { -accountBalance(it.id) }

/** 净资产 = 全部资产 - 负债（等价于所有账户余额之和） */
fun AppData.netWorthCents(): Long = totalAssetsCents() - totalLiabilitiesCents()

/** 某个自然月末的资产快照（用于资产管家「资产趋势」折线图） */
data class AssetMonthPoint(
    val ym: YearMonth,
    val totalAssetsCents: Long,
    val netWorthCents: Long,
    val liabilitiesCents: Long,
)

/** 截至 ym 月末的资产快照：账户初始余额 + 该月末之前（不含下月）的全部流水 */
fun AppData.assetSnapshotAt(ym: YearMonth): AssetMonthPoint {
    val endExclusive = ym.plusMonths(1).atDay(1).atStartOfDay(zone()).toInstant().toEpochMilli()
    val balances = accounts.associate { it.id to it.initialCents }.toMutableMap()
    fun addBalance(id: String?, delta: Long) {
        if (id == null) return
        val cur = balances[id] ?: return
        balances[id] = cur + delta
    }
    txns.forEach { t ->
        if (t.timeMillis < endExclusive) {
            when (t.type) {
                TxnType.INCOME -> addBalance(t.accountId, t.amountCents)
                TxnType.EXPENSE -> addBalance(t.accountId, -t.amountCents)
                TxnType.TRANSFER -> {
                    addBalance(t.accountId, -t.amountCents)
                    addBalance(t.toAccountId, t.amountCents)
                }
            }
        }
    }
    var totalAssets = 0L
    var totalLiabilities = 0L
    accounts.forEach { acc ->
        val balance = balances[acc.id] ?: 0L
        if (acc.isLiability()) totalLiabilities -= balance else totalAssets += balance
    }
    return AssetMonthPoint(
        ym = ym,
        totalAssetsCents = totalAssets,
        netWorthCents = totalAssets - totalLiabilities,
        liabilitiesCents = totalLiabilities,
    )
}

/** 最近 months 个自然月（含 endMonth）的月末资产快照，按月份从早到晚排列 */
fun AppData.assetTrend(endMonth: YearMonth, months: Int): List<AssetMonthPoint> =
    (months - 1 downTo 0).map { assetSnapshotAt(endMonth.minusMonths(it.toLong())) }

private fun zone(): ZoneId = ZoneId.systemDefault()

fun Txn.localDate(): java.time.LocalDate =
    java.time.Instant.ofEpochMilli(timeMillis).atZone(zone()).toLocalDate()

fun Txn.localDateTime(): java.time.LocalDateTime =
    java.time.Instant.ofEpochMilli(timeMillis).atZone(zone()).toLocalDateTime()

fun Txn.ym(): YearMonth = YearMonth.from(localDate())

fun AppData.txnsInMonth(ym: YearMonth): List<Txn> = txns.filter { it.ym() == ym }

fun List<Txn>.sumBy(type: TxnType): Long = filter { it.type == type }.sumOf { it.amountCents }

fun AppData.expenseInMonth(ym: YearMonth): Long = txnsInMonth(ym).filter { it.type == TxnType.EXPENSE }.sumOf { it.amountCents }

fun AppData.incomeInMonth(ym: YearMonth): Long = txnsInMonth(ym).filter { it.type == TxnType.INCOME }.sumOf { it.amountCents }

/** 所有出现过的标签（含回收站），用于兼容旧逻辑 */
fun AppData.allTags(): List<String> =
    (txns.flatMap { it.tags } + trash.flatMap { it.txn.tags }).filter { it.isNotBlank() }.distinct().sorted()

/** 某个分类专属的标签列表；分类不存在（未分类/转账）时为空 */
fun AppData.categoryTags(categoryId: String?): List<String> =
    categoryOf(categoryId)?.tags?.filter { it.isNotBlank() }?.distinct() ?: emptyList()