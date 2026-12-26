package com.qingzhang.ledger.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * 本地 JSON 文件存储。数据文件：files/ledger.json
 * 导入前备份：files/ledger.before-import.json
 *
 * schema 保持 1：tags / trash / hideAmounts / defaultType 为可选字段，旧备份仍可导入。
 */
class LedgerStore(context: Context) {
    private val appContext = context.applicationContext
    private val file = File(appContext.filesDir, "ledger.json")
    private val backupFile = File(appContext.filesDir, "ledger.before-import.json")

    /** 最近一次 load 是否因解析异常回退到了空账本（用于在线更新后识别加载异常，绝不静默丢数据） */
    var lastLoadFailed: Boolean = false
        private set

    fun load(): AppData {
        if (!file.exists()) {
            lastLoadFailed = false
            // 首次启动：写入带虚构流水的示例账本，方便直接查看概览与账单图表效果
            val seed = SeedData.demo()
            save(seed)
            return seed
        }
        return try {
            decode(file.readText(Charsets.UTF_8)).also { lastLoadFailed = false }
        } catch (e: Exception) {
            lastLoadFailed = true
            SeedData.default()
        }
    }

    fun save(data: AppData) {
        val tmp = File(appContext.filesDir, "ledger.json.tmp")
        tmp.writeText(encode(data).toString(2), Charsets.UTF_8)
        if (!tmp.renameTo(file)) {
            file.delete()
            if (!tmp.renameTo(file)) {
                file.writeText(encode(data).toString(2), Charsets.UTF_8)
            }
        }
    }

    fun exportJson(data: AppData): String = encode(data).toString(2)

    /** 解析并校验导入的 JSON；不修改本地文件。返回 null 表示格式不合法。 */
    fun parseImport(text: String): AppData? {
        return try {
            decode(text)
        } catch (e: Exception) {
            null
        }
    }

    /** 导入前把当前数据另存一份到 ledger.before-import.json */
    fun writeBeforeImportBackup(current: AppData) {
        try {
            backupFile.writeText(encode(current).toString(2), Charsets.UTF_8)
        } catch (_: Exception) {
        }
    }

    private fun txnJson(t: Txn): JSONObject = JSONObject().apply {
        put("id", t.id)
        put("type", t.type.name)
        put("amountCents", t.amountCents)
        put("categoryId", t.categoryId ?: JSONObject.NULL)
        put("accountId", t.accountId)
        put("toAccountId", t.toAccountId ?: JSONObject.NULL)
        put("timeMillis", t.timeMillis)
        put("note", t.note)
        put("tags", JSONArray().apply { t.tags.forEach { put(it) } })
    }

    private fun giftJson(g: GiftRecord): JSONObject = JSONObject().apply {
        put("id", g.id)
        put("personName", g.personName)
        put("direction", g.direction.name)
        put("amountCents", g.amountCents)
        put("occasion", g.occasion)
        put("dateMillis", g.dateMillis)
        put("note", g.note)
        put("linkedTxnId", g.linkedTxnId ?: JSONObject.NULL)
        put("createdAt", g.createdAt)
    }

    private fun giftFromJson(o: JSONObject): GiftRecord {
        val direction = try {
            GiftDirection.valueOf(o.optString("direction", "OUT"))
        } catch (_: Exception) {
            GiftDirection.OUT
        }
        val amount = o.getLong("amountCents")
        require(amount > 0L) { "gift amount must be positive" }
        val name = o.getString("personName").trim()
        require(name.isNotEmpty()) { "gift personName empty" }
        val linked = if (o.isNull("linkedTxnId")) null else o.optString("linkedTxnId").ifEmpty { null }
        return GiftRecord(
            id = o.getString("id"),
            personName = name,
            direction = direction,
            amountCents = amount,
            occasion = o.optString("occasion", "红包").trim().ifEmpty { "红包" },
            dateMillis = o.getLong("dateMillis"),
            note = o.optString("note", ""),
            linkedTxnId = linked,
            createdAt = o.optLong("createdAt", o.getLong("dateMillis")),
        )
    }

    private fun txnFromJson(o: JSONObject): Txn {
        val cat = if (o.isNull("categoryId")) null else o.optString("categoryId").ifEmpty { null }
        val to = if (o.isNull("toAccountId")) null else o.optString("toAccountId").ifEmpty { null }
        val tags = mutableListOf<String>()
        o.optJSONArray("tags")?.let { arr ->
            for (j in 0 until arr.length()) {
                val s = arr.optString(j, "").trim()
                if (s.isNotEmpty()) tags += s
            }
        }
        return Txn(
            id = o.getString("id"),
            type = TxnType.valueOf(o.getString("type")),
            amountCents = o.getLong("amountCents"),
            categoryId = cat,
            accountId = o.getString("accountId"),
            toAccountId = to,
            timeMillis = o.getLong("timeMillis"),
            note = o.optString("note", ""),
            tags = tags,
        )
    }

    fun encode(data: AppData): JSONObject {
        val root = JSONObject()
        root.put("app", "qingzhang")
        root.put("schema", data.schema)
        root.put("monthlyBudgetCents", data.monthlyBudgetCents)
        root.put("hideAmounts", data.hideAmounts)
        root.put("defaultType", data.defaultType.name)
        root.put("hiddenTransferNotes", JSONArray().apply { data.hiddenTransferNotes.forEach { put(it) } })
        root.put("isDemo", data.isDemo)
        root.put("theme", data.theme.name)
        root.put("accounts", JSONArray().apply {
            data.accounts.forEach { a ->
                put(JSONObject().apply {
                    put("id", a.id)
                    put("name", a.name)
                    put("kind", a.kind)
                    put("initialCents", a.initialCents)
                    put("colorArgb", a.colorArgb)
                })
            }
        })
        root.put("categories", JSONArray().apply {
            data.categories.forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id)
                    put("name", c.name)
                    put("type", c.type.name)
                    put("emoji", c.emoji)
                    put("colorArgb", c.colorArgb)
                    put("tags", JSONArray().apply { c.tags.forEach { put(it) } })
                    put("notes", JSONArray().apply { c.notes.forEach { put(it) } })
                    put("hiddenNotes", JSONArray().apply { c.hiddenNotes.forEach { put(it) } })
                })
            }
        })
        root.put("txns", JSONArray().apply {
            data.txns.forEach { t -> put(txnJson(t)) }
        })
        root.put("trash", JSONArray().apply {
            data.trash.forEach { e ->
                put(JSONObject().apply {
                    put("txn", txnJson(e.txn))
                    put("deletedAt", e.deletedAt)
                })
            }
        })
        root.put("giftRecords", JSONArray().apply {
            data.giftRecords.forEach { g -> put(giftJson(g)) }
        })
        return root
    }

    /** 解析失败抛出异常 */
    fun decode(text: String): AppData {
        val root = JSONObject(text)
        val schema = root.optInt("schema", -1)
        require(schema == 1) { "unsupported schema: $schema" }
        val budget = root.optLong("monthlyBudgetCents", 0L)
        val hideAmounts = root.optBoolean("hideAmounts", false)
        val defaultType = try {
            TxnType.valueOf(root.optString("defaultType", "EXPENSE"))
        } catch (_: Exception) {
            TxnType.EXPENSE
        }
        val accounts = mutableListOf<Account>()
        val accArr = root.optJSONArray("accounts") ?: throw IllegalArgumentException("missing accounts")
        for (i in 0 until accArr.length()) {
            val o = accArr.getJSONObject(i)
            accounts += Account(
                id = o.getString("id"),
                name = o.getString("name"),
                kind = o.optString("kind", "现金"),
                initialCents = o.optLong("initialCents", 0L),
                colorArgb = o.optLong("colorArgb", 0xFF5B7CFA),
            )
        }
        val categories = mutableListOf<Category>()
        val catArr = root.optJSONArray("categories") ?: throw IllegalArgumentException("missing categories")
        for (i in 0 until catArr.length()) {
            val o = catArr.getJSONObject(i)
            val catTags = mutableListOf<String>()
            o.optJSONArray("tags")?.let { arr ->
                for (j in 0 until arr.length()) {
                    val s = arr.optString(j, "").trim()
                    if (s.isNotEmpty() && s !in catTags) catTags += s
                }
            }
            val catNotes = mutableListOf<String>()
            o.optJSONArray("notes")?.let { arr ->
                for (j in 0 until arr.length()) {
                    val s = arr.optString(j, "").trim()
                    if (s.isNotEmpty() && s !in catNotes) catNotes += s
                }
            }
            val catHiddenNotes = mutableListOf<String>()
            o.optJSONArray("hiddenNotes")?.let { arr ->
                for (j in 0 until arr.length()) {
                    val s = arr.optString(j, "").trim()
                    if (s.isNotEmpty() && s !in catHiddenNotes) catHiddenNotes += s
                }
            }
            categories += Category(
                id = o.getString("id"),
                name = o.getString("name"),
                type = TxnType.valueOf(o.getString("type")),
                emoji = o.optString("emoji", "📝"),
                colorArgb = o.optLong("colorArgb", 0xFF8B93A7),
                tags = catTags,
                notes = catNotes,
                hiddenNotes = catHiddenNotes,
            )
        }
        val txns = mutableListOf<Txn>()
        val txnArr = root.optJSONArray("txns") ?: throw IllegalArgumentException("missing txns")
        for (i in 0 until txnArr.length()) {
            txns += txnFromJson(txnArr.getJSONObject(i))
        }
        val trash = mutableListOf<TrashEntry>()
        root.optJSONArray("trash")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val t = o.optJSONObject("txn") ?: continue
                trash += TrashEntry(txnFromJson(t), o.optLong("deletedAt", 0L))
            }
        }
        require(accounts.isNotEmpty()) { "accounts empty" }
        // 兼容旧数据：分类未保存 tags 时，从流水 / 回收站里该分类用过的标签回填
        val derived = linkedMapOf<String, LinkedHashSet<String>>()
        (txns.map { it } + trash.map { it.txn }).forEach { t ->
            val cid = t.categoryId ?: return@forEach
            t.tags.forEach { s ->
                val v = s.trim()
                if (v.isNotEmpty()) derived.getOrPut(cid) { linkedSetOf() }.add(v)
            }
        }
        // 兼容旧数据：分类未保存 notes 时，从流水 / 回收站里该分类用过的备注回填，并合并内置备注（餐饮：早餐/午餐/晚餐）
        val derivedNotes = linkedMapOf<String, LinkedHashSet<String>>()
        (txns.sortedByDescending { it.timeMillis } + trash.map { it.txn }.sortedByDescending { it.timeMillis }).forEach { t ->
            val cid = t.categoryId ?: return@forEach
            val v = t.note.trim()
            if (v.isNotEmpty()) derivedNotes.getOrPut(cid) { linkedSetOf() }.add(v)
        }
        val categoriesWithTags = categories.map { c ->
            val extraTags = derived[c.id]?.filter { it !in c.tags }.orEmpty()
            val hidden = c.hiddenNotes.toSet()
            val allNotes = linkedSetOf<String>()
            builtInCategoryNotes(c.name).forEach { if (it !in hidden) allNotes.add(it) }
            c.notes.forEach { if (it !in hidden) allNotes.add(it) }
            derivedNotes[c.id]?.forEach { if (it !in hidden) allNotes.add(it) }
            if (extraTags.isEmpty() && allNotes.toList() == c.notes) c
            else c.copy(tags = c.tags + extraTags, notes = allNotes.toList())
        }
        val hiddenTransferNotes = mutableListOf<String>()
        root.optJSONArray("hiddenTransferNotes")?.let { arr ->
            for (j in 0 until arr.length()) {
                val s = arr.optString(j, "").trim()
                if (s.isNotEmpty() && s !in hiddenTransferNotes) hiddenTransferNotes += s
            }
        }
        val theme = try {
            AppTheme.valueOf(root.optString("theme", AppTheme.MIDNIGHT.name))
        } catch (_: Exception) {
            AppTheme.MIDNIGHT
        }
        val giftRecords = mutableListOf<GiftRecord>()
        root.optJSONArray("giftRecords")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                try {
                    giftRecords += giftFromJson(o)
                } catch (_: Exception) {
                    // 单条人情记录损坏时跳过该条，不影响账本其余数据恢复
                }
            }
        }
        return AppData(
            schema = schema,
            monthlyBudgetCents = budget,
            accounts = accounts,
            categories = categoriesWithTags,
            txns = txns,
            hideAmounts = hideAmounts,
            defaultType = defaultType,
            trash = trash,
            hiddenTransferNotes = hiddenTransferNotes,
            isDemo = root.optBoolean("isDemo", false),
            theme = theme,
            giftRecords = giftRecords,
        )
    }
}