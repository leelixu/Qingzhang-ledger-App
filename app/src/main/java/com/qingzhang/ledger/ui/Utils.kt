package com.qingzhang.ledger.ui

import com.qingzhang.ledger.data.Txn
import com.qingzhang.ledger.data.localDateTime
import com.qingzhang.ledger.data.TxnType
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private val zone: ZoneId get() = ZoneId.systemDefault()

fun formatMoney(cents: Long): String {
    val sign = if (cents < 0) "-" else ""
    val a = abs(cents)
    return String.format(Locale.US, "%s¥%,d.%02d", sign, a / 100, a % 100)
}

fun formatSignedMoney(cents: Long): String {
    val sign = if (cents < 0) "-" else ""
    val a = abs(cents)
    return String.format(Locale.US, "%s¥%,d.%02d", sign, a / 100, a % 100)
}

fun formatAmountText(cents: Long): String {
    // 用于大号金额展示：¥12.00
    return formatMoney(cents)
}

fun formatYuanPlain(cents: Long): String = String.format(Locale.US, "%.2f", cents / 100.0)

fun parseYuanToCents(text: String): Long? {
    val t = text.trim().replace("¥", "").replace(",", "")
    if (t.isEmpty()) return null
    return try {
        val v = t.toDouble()
        if (v.isNaN() || v.isInfinite()) return null
        Math.round(v * 100.0)
    } catch (e: Exception) {
        null
    }
}

fun YearMonth.title(): String = "${year}年${monthValue}月"

fun YearMonth.prev(): YearMonth = minusMonths(1)
fun YearMonth.next(): YearMonth = plusMonths(1)

fun Long.toLocalDate(): LocalDate = Instant.ofEpochMilli(this).atZone(zone).toLocalDate()
fun Long.toLocalDateTime(): LocalDateTime = Instant.ofEpochMilli(this).atZone(zone).toLocalDateTime()

fun LocalDateTime.toMillis(): Long = atZone(zone).toInstant().toEpochMilli()

fun dayLabel(date: LocalDate): String {
    val week = when (date.dayOfWeek.value) {
        1 -> "周一"; 2 -> "周二"; 3 -> "周三"; 4 -> "周四"; 5 -> "周五"; 6 -> "周六"; else -> "周日"
    }
    return "${date.monthValue}月${date.dayOfMonth}日 $week"
}

fun dayLabelWithYear(date: LocalDate): String = "${date.year}年${date.monthValue}月${date.dayOfMonth}日"

fun timeLabel(t: Txn): String = DateTimeFormatter.ofPattern("HH:mm").format(t.localDateTime())

fun txnTitle(t: Txn, categoryName: String): String = when (t.type) {
    TxnType.TRANSFER -> "转账"
    else -> if (t.note.isBlank()) categoryName else t.note
}

fun txnSubtitle(t: Txn, accountName: String, toAccountName: String?): String {
    return when (t.type) {
        TxnType.TRANSFER -> "$accountName → ${toAccountName ?: "?"}"
        else -> "${DateTimeFormatter.ofPattern("HH:mm").format(t.localDateTime())} · $accountName"
    }
}

fun nowMillis(): Long = System.currentTimeMillis()

fun formatPercentTenth(tenth: Long): String = "${tenth / 10}.${tenth % 10}%"

fun monthStartMillis(ym: YearMonth): Long =
    ym.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()

fun monthEndMillis(ym: YearMonth): Long =
    ym.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()

@Suppress("unused")
private fun legacyFormat(ms: Long): String = SimpleDateFormat("yyyy-MM-dd", Locale.CHINA).format(Date(ms))