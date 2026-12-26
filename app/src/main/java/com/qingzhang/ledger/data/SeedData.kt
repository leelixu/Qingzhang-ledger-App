package com.qingzhang.ledger.data

import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

object SeedData {
    val colors = listOf(
        0xFFF97316, // orange
        0xFF22C55E, // green
        0xFF3B82F6, // blue
        0xFFA855F7, // purple
        0xFFEC4899, // pink
        0xFF14B8A6, // teal
        0xFFEAB308, // yellow
        0xFFEF4444, // red
        0xFF6366F1, // indigo
        0xFF06B6D4, // cyan
        0xFF84CC16, // lime
        0xFFF43F5E, // rose
    )

    fun default(): AppData {
        val accounts = listOf(
            Account("acc_cash", "现金", "现金", 0L, 0xFF22C55E),
            Account("acc_alipay", "支付宝", "钱包", 0L, 0xFF3B82F6),
            Account("acc_wechat", "微信", "钱包", 0L, 0xFF14B8A6),
            Account("acc_bank", "银行卡", "储蓄卡", 0L, 0xFF6366F1),
        )
        val expenseNames = listOf(
            "餐饮" to "🍜", "咖啡饮品" to "☕", "交通" to "🚌", "购物" to "🛍️",
            "日用" to "🛁", "居住" to "🏠", "娱乐" to "🎮", "通讯" to "📱",
            "医疗" to "💊", "学习" to "📚", "人情" to "🎁", "旅行" to "✈️",
            "运动" to "🏃", "其他" to "📦",
        )
        val incomeNames = listOf(
            "工资" to "💼", "奖金" to "🎉", "理财" to "📈", "兼职" to "💻", "其他" to "💰",
        )
        val cats = mutableListOf<Category>()
        expenseNames.forEachIndexed { i, (name, emoji) ->
            cats += Category(
                "cat_e_$i", name, TxnType.EXPENSE, emoji, colors[i % colors.size],
                notes = builtInCategoryNotes(name),
            )
        }
        incomeNames.forEachIndexed { i, (name, emoji) ->
            cats += Category("cat_i_$i", name, TxnType.INCOME, emoji, colors[(i + 5) % colors.size])
        }
        return AppData(schema = 1, monthlyBudgetCents = 0L, accounts = accounts, categories = cats, txns = emptyList())
    }

    /**
     * 首次启动的示例账本：生成近 6 个月的虚构流水（含收入、支出、转账、预算与信用卡负债），
     * 方便第一次打开就能看到概览、月/年账单图表与资产趋势的效果；
     * isDemo = true，用户在概览提示条确认“清空并开始记账”后恢复为默认空白账本。
     */
    fun demo(today: LocalDate = LocalDate.now()): AppData {
        val base = default()
        val accounts = base.accounts.map { a ->
            val initial = when (a.id) {
                "acc_cash" -> 50_000L
                "acc_alipay" -> 800_000L
                "acc_wechat" -> 1_200_000L
                "acc_bank" -> 3_500_000L
                else -> a.initialCents
            }
            a.copy(initialCents = initial)
        } + Account("acc_credit", "信用卡", "信用卡", 0L, 0xFFF43F5E)
        val categories = base.categories
        val catByName = categories.associateBy { it.name }
        val txns = mutableListOf<Txn>()
        var seq = 0
        val zone = ZoneId.systemDefault()

        fun addTx(
            date: LocalDate,
            hour: Int,
            minute: Int,
            type: TxnType,
            amountCents: Long,
            categoryName: String?,
            accountId: String,
            toAccountId: String? = null,
            note: String = "",
            tags: List<String> = emptyList(),
        ) {
            if (date.isAfter(today)) return
            val millis = date.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()
            txns += Txn(
                id = "demo_${seq++}",
                type = type,
                amountCents = amountCents,
                categoryId = if (type == TxnType.TRANSFER) null else catByName[categoryName]?.id,
                accountId = accountId,
                toAccountId = if (type == TxnType.TRANSFER) toAccountId else null,
                timeMillis = millis,
                note = note,
                tags = tags,
            )
        }

        val currentYm = YearMonth.from(today)
        for (offset in 5 downTo 0) {
            val ym = currentYm.minusMonths(offset.toLong())
            val isCurrent = offset == 0
            val historyLimit = if (isCurrent) today.dayOfMonth - 1 else ym.lengthOfMonth()

            fun e(day: Int, hour: Int, minute: Int, cat: String, cents: Long, acc: String, note: String = "", tags: List<String> = emptyList()) {
                if (day > historyLimit) return
                addTx(ym.atDay(day), hour, minute, TxnType.EXPENSE, cents, cat, acc, note = note, tags = tags)
            }

            // 每月固定收支与转账：当月也保证有工资、理财收益等，任何日期首次打开都有内容
            addTx(ym.atDay(1), 9, 0, TxnType.EXPENSE, 230_000, "居住", "acc_bank", note = "房租")
            val salaryDay = if (isCurrent) minOf(10, today.dayOfMonth) else 10
            addTx(ym.atDay(salaryDay), 9, 30, TxnType.INCOME, 1_250_000, "工资", "acc_bank", note = "${ym.monthValue}月工资")
            val transferDay = if (isCurrent) minOf(2, today.dayOfMonth) else 2
            addTx(ym.atDay(transferDay), 10, 0, TxnType.TRANSFER, 150_000, null, "acc_bank", "acc_alipay", note = "生活费")
            val investDay = if (isCurrent) minOf(15, today.dayOfMonth) else 15
            addTx(ym.atDay(investDay), 15, 20, TxnType.INCOME, 8_640L + (5 - offset) * 420L, "理财", "acc_alipay", note = "理财收益")
            if (!isCurrent || today.dayOfMonth >= 21) {
                addTx(ym.atDay(21), 10, 30, TxnType.TRANSFER, 30_000, null, "acc_bank", "acc_credit", note = "还信用卡")
            }

            // 每月日常流水（当月只生成今天之前的固定日程，今天单独放在最后）
            e(2, 18, 30, "购物", 28_650, "acc_alipay", "超市采购", listOf("采购"))
            e(3, 8, 10, "餐饮", 1_500, "acc_wechat", "早餐")
            e(3, 8, 40, "交通", 600, "acc_alipay", "地铁")
            e(3, 10, 25, "咖啡饮品", 2_600, "acc_wechat", "美式")
            e(4, 12, 15, "餐饮", 4_200, "acc_wechat", "午餐")
            e(4, 19, 40, "日用", 6_990, "acc_alipay", "洗衣液")
            e(4, 20, 30, "娱乐", 6_800, "acc_credit", "电影")
            e(5, 9, 20, "通讯", 5_900, "acc_alipay", "手机话费")
            e(5, 19, 10, "餐饮", 5_800, "acc_wechat", "朋友聚餐", listOf("聚餐"))
            e(6, 10, 40, "咖啡饮品", 3_200, "acc_alipay", "周末咖啡")
            e(6, 16, 30, "餐饮", 8_860, "acc_wechat", "买菜")
            e(6, 20, 0, "购物", 19_900, "acc_credit", "日用品")
            e(7, 8, 20, "餐饮", 1_200, "acc_wechat", "早餐")
            e(7, 18, 10, "交通", 1_800, "acc_alipay", "打车")
            e(7, 15, 20, "咖啡饮品", 2_200, "acc_wechat", "下午茶")
            e(8, 12, 20, "餐饮", 3_500, "acc_wechat", "午餐")
            e(8, 18, 40, "居住", 12_800, "acc_bank", "水电燃气")
            e(8, 20, 10, "运动", 19_900, "acc_alipay", "健身月卡")
            e(9, 10, 15, "咖啡饮品", 2_800, "acc_wechat", "拿铁")
            e(9, 8, 45, "交通", 600, "acc_alipay", "地铁")
            e(9, 19, 0, "餐饮", 4_600, "acc_wechat", "晚餐")
            e(11, 8, 15, "餐饮", 1_400, "acc_wechat", "早餐")
            e(11, 12, 25, "餐饮", 3_800, "acc_alipay", "午餐")
            e(11, 20, 20, "学习", 4_500, "acc_alipay", "书籍")
            e(12, 10, 35, "咖啡饮品", 3_000, "acc_wechat", "拿铁")
            e(12, 19, 30, "购物", 32_860, "acc_alipay", "外套")
            e(13, 12, 10, "餐饮", 3_200, "acc_wechat", "午餐")
            e(13, 15, 5, "医疗", 6_800, "acc_alipay", "药品")
            e(13, 20, 40, "娱乐", 12_800, "acc_credit", "游戏")
            e(14, 15, 15, "咖啡饮品", 3_600, "acc_alipay", "下午茶")
            e(14, 19, 20, "餐饮", 8_800, "acc_wechat", "火锅")
            e(14, 8, 35, "交通", 600, "acc_alipay", "地铁")
            e(15, 8, 15, "餐饮", 1_350, "acc_wechat", "早餐")
            e(15, 17, 40, "日用", 4_590, "acc_alipay", "纸巾")
            e(16, 12, 20, "餐饮", 3_600, "acc_wechat", "午餐")
            e(16, 10, 50, "咖啡饮品", 2_600, "acc_wechat", "美式")
            e(16, 18, 30, "通讯", 9_900, "acc_alipay", "宽带续费")
            e(17, 8, 10, "餐饮", 1_200, "acc_alipay", "早餐")
            e(17, 18, 35, "交通", 1_400, "acc_alipay", "打车")
            e(17, 20, 15, "购物", 15_800, "acc_credit", "生活用品")
            e(18, 12, 30, "餐饮", 4_000, "acc_wechat", "午餐")
            e(18, 15, 30, "咖啡饮品", 3_200, "acc_alipay", "周末咖啡")
            e(18, 19, 0, "人情", 20_000, "acc_wechat", "随礼")
            e(19, 8, 20, "餐饮", 1_500, "acc_wechat", "早餐")
            e(19, 8, 50, "交通", 600, "acc_alipay", "地铁")
            e(19, 19, 10, "餐饮", 5_200, "acc_wechat", "晚餐")
            e(21, 10, 20, "咖啡饮品", 2_800, "acc_wechat", "拿铁")
            e(21, 12, 25, "餐饮", 3_500, "acc_alipay", "午餐")
            e(22, 8, 15, "餐饮", 1_600, "acc_wechat", "早餐")
            e(22, 8, 45, "交通", 600, "acc_alipay", "地铁")
            e(22, 18, 50, "购物", 23_800, "acc_alipay", "超市采购", listOf("采购"))
            e(23, 15, 20, "咖啡饮品", 3_200, "acc_wechat", "下午茶")
            e(23, 19, 15, "餐饮", 4_800, "acc_wechat", "晚餐")
            e(23, 20, 40, "娱乐", 6_800, "acc_alipay", "电影")
            e(24, 12, 15, "餐饮", 3_800, "acc_alipay", "午餐")
            e(24, 18, 30, "日用", 5_900, "acc_wechat", "日用品")
            e(25, 10, 30, "咖啡饮品", 2_600, "acc_wechat", "美式")
            e(25, 18, 20, "交通", 1_800, "acc_alipay", "打车")
            e(26, 18, 40, "餐饮", 6_200, "acc_wechat", "周末聚餐", listOf("聚餐"))
            e(26, 15, 0, "购物", 17_900, "acc_alipay", "运动鞋")
            e(27, 19, 0, "娱乐", 9_800, "acc_wechat", "演出")
            e(27, 12, 20, "餐饮", 2_800, "acc_wechat", "午餐")
            e(28, 10, 20, "咖啡饮品", 3_000, "acc_alipay", "拿铁")
            e(28, 16, 40, "日用", 3_990, "acc_wechat", "清洁用品")
            e(28, 19, 20, "餐饮", 4_500, "acc_wechat", "晚餐")

            // 不同月份的额外流水，让账单图表、收入对比与资产趋势更有起伏
            when (offset) {
                5 -> addTx(ym.atDay(20), 14, 0, TxnType.EXPENSE, 68_000, "旅行", "acc_alipay", note = "周边游")
                4 -> {
                    addTx(ym.atDay(14), 11, 0, TxnType.EXPENSE, 12_000, "医疗", "acc_alipay", note = "体检")
                    addTx(ym.atDay(20), 19, 0, TxnType.EXPENSE, 30_000, "人情", "acc_wechat", note = "生日礼物")
                    addTx(ym.atDay(21), 20, 0, TxnType.INCOME, 20_000, "其他", "acc_wechat", note = "闲置出售")
                }
                3 -> {
                    addTx(ym.atDay(12), 19, 0, TxnType.EXPENSE, 19_900, "学习", "acc_alipay", note = "线上课程")
                    addTx(ym.atDay(20), 10, 0, TxnType.EXPENSE, 29_900, "运动", "acc_alipay", note = "运动装备")
                    addTx(ym.atDay(22), 15, 0, TxnType.EXPENSE, 16_800, "娱乐", "acc_wechat", note = "周末出游")
                }
                2 -> {
                    addTx(ym.atDay(18), 20, 0, TxnType.INCOME, 80_000, "兼职", "acc_alipay", note = "设计兼职")
                    addTx(ym.atDay(20), 19, 30, TxnType.EXPENSE, 12_800, "学习", "acc_wechat", note = "书籍")
                    addTx(ym.atDay(23), 14, 0, TxnType.EXPENSE, 26_800, "购物", "acc_wechat", note = "换季衣物")
                }
                1 -> {
                    addTx(ym.atDay(16), 12, 30, TxnType.EXPENSE, 59_900, "购物", "acc_alipay", note = "蓝牙耳机")
                    addTx(ym.atDay(20), 18, 30, TxnType.EXPENSE, 30_000, "人情", "acc_wechat", note = "节日红包")
                    addTx(ym.atDay(26), 20, 0, TxnType.EXPENSE, 16_800, "娱乐", "acc_wechat", note = "聚会")
                }
                0 -> {
                    val bonusDay = if (today.dayOfMonth >= 5) today.dayOfMonth - 4 else today.dayOfMonth
                    addTx(ym.atDay(bonusDay), 10, 5, TxnType.INCOME, 150_000, "奖金", "acc_bank", note = "年终项目奖金")
                    val shopDay = if (today.dayOfMonth >= 16) 16 else today.dayOfMonth
                    addTx(ym.atDay(shopDay), 20, 30, TxnType.EXPENSE, 26_800, "购物", "acc_alipay", note = "冬装")
                }
            }

            // 今天固定有 4 笔示例流水，概览页“今日流水”不会为空
            if (isCurrent) {
                addTx(today, 7, 40, TxnType.EXPENSE, 600, "交通", "acc_alipay", note = "地铁")
                addTx(today, 8, 15, TxnType.EXPENSE, 1_500, "餐饮", "acc_wechat", note = "早餐")
                addTx(today, 9, 30, TxnType.EXPENSE, 2_800, "咖啡饮品", "acc_wechat", note = "拿铁")
                addTx(today, 12, 10, TxnType.EXPENSE, 4_200, "餐饮", "acc_alipay", note = "午餐")
            }
        }

        // 把示例流水里用到的备注和标签同步进各分类历史，使首次点击备注就能快速选择
        val derivedNotes = linkedMapOf<String, LinkedHashSet<String>>()
        val derivedTags = linkedMapOf<String, LinkedHashSet<String>>()
        txns.sortedByDescending { it.timeMillis }.forEach { t ->
            val cid = t.categoryId ?: return@forEach
            val n = t.note.trim()
            if (n.isNotEmpty()) derivedNotes.getOrPut(cid) { linkedSetOf() }.add(n)
            t.tags.forEach { tag ->
                val v = tag.trim()
                if (v.isNotEmpty()) derivedTags.getOrPut(cid) { linkedSetOf() }.add(v)
            }
        }
        val categoriesWithHistory = categories.map { c ->
            val notes = linkedSetOf<String>()
            c.notes.forEach { notes.add(it) }
            derivedNotes[c.id]?.forEach { notes.add(it) }
            val tags = (c.tags + derivedTags[c.id].orEmpty()).distinct()
            if (notes.toList() == c.notes && tags == c.tags) c else c.copy(tags = tags, notes = notes.toList())
        }

        return AppData(
            schema = 1,
            monthlyBudgetCents = 650_000L,
            accounts = accounts,
            categories = categoriesWithHistory,
            txns = txns.sortedBy { it.timeMillis },
            isDemo = true,
        )
    }
}