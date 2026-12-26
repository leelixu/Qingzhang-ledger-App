package com.qingzhang.ledger.update

import android.content.Context
import com.qingzhang.ledger.data.AppData
import com.qingzhang.ledger.data.LedgerStore
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 在线更新前后的账本快照与待更新标记。
 * 正常同签名覆盖安装由 Android 自动保留 files/ledger.json；这里的快照用于更新前兜底和手动恢复。
 */
object UpdateBackupManager {
    private const val PREFS = "online_update_prefs"
    private const val KEY_OLD_VC = "pending_old_version_code"
    private const val KEY_TARGET_VC = "pending_target_version_code"
    private const val KEY_BACKUP_NAME = "pending_backup_name"
    private const val KEY_BACKUP_SHA = "pending_backup_sha256"
    private const val KEY_CREATED_AT = "pending_created_at"
    private const val MAX_BACKUPS = 5
    private const val PENDING_TTL_MS = 7L * 24L * 60L * 60L * 1000L

    private fun backupDir(context: Context): File =
        File(context.filesDir, "update_backups").apply { if (!exists()) mkdirs() }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /**
     * 在真正调起系统安装器之前执行：
     * 先把内存账本原子落盘到 ledger.json，再原样读取并做 parseImport 校验，最后独立备份并同步写入待更新标记。
     */
    fun createBackupBeforeInstall(
        context: Context,
        currentData: AppData,
        targetVersionCode: Long,
    ): UpdateBackupItem {
        val store = LedgerStore(context)
        store.save(currentData)
        val sourceFile = File(context.filesDir, "ledger.json")
        if (!sourceFile.exists() || sourceFile.length() == 0L) {
            throw UpdateException("本地账本文件异常，已停止更新以防丢数据")
        }
        val rawText = sourceFile.readText(Charsets.UTF_8)
        val parsed = store.parseImport(rawText)
            ?: throw UpdateException("本地账本 JSON 校验失败，已停止更新。请先尝试导出账本备份。")
        if (parsed.txns.size != currentData.txns.size || parsed.giftRecords.size != currentData.giftRecords.size) {
            throw UpdateException("落盘账本与当前内存数据不一致，已停止更新，请重试")
        }

        val dir = backupDir(context)
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val oldCode = GitHubUpdateClient.currentVersionCode(context)
        var file = File(dir, "ledger_before_update_${oldCode}_$stamp.json")
        var suffix = 1
        while (file.exists()) {
            file = File(dir, "ledger_before_update_${oldCode}_${stamp}_$suffix.json")
            suffix++
        }
        val tmp = File(dir, file.name + ".tmp")
        if (tmp.exists()) tmp.delete()
        tmp.writeText(rawText, Charsets.UTF_8)
        if (!tmp.renameTo(file)) {
            tmp.copyTo(file, overwrite = true)
            tmp.delete()
        }

        val savedText = file.readText(Charsets.UTF_8)
        val savedParsed = store.parseImport(savedText)
            ?: throw UpdateException("更新前备份写入后校验失败，已停止更新")
        val sha = GitHubUpdateClient.sha256File(file)
        val now = System.currentTimeMillis()
        file.setLastModified(now)

        pruneOldBackups(context)
        val committed = prefs(context).edit()
            .putLong(KEY_OLD_VC, oldCode)
            .putLong(KEY_TARGET_VC, targetVersionCode)
            .putString(KEY_BACKUP_NAME, file.name)
            .putString(KEY_BACKUP_SHA, sha)
            .putLong(KEY_CREATED_AT, now)
            .commit()
        if (!committed) {
            throw UpdateException("无法保存更新标记，已停止安装以保护账本数据")
        }

        return UpdateBackupItem(
            fileName = file.name,
            filePath = file.absolutePath,
            createdAtMillis = now,
            sizeBytes = file.length(),
            txnCount = savedParsed.txns.size,
            trashCount = savedParsed.trash.size,
            giftCount = savedParsed.giftRecords.size,
            sha256 = sha,
        )
    }

    fun listBackups(context: Context): List<UpdateBackupItem> {
        val store = LedgerStore(context)
        val files = backupDir(context).listFiles { f ->
            f.isFile && f.name.startsWith("ledger_before_update_") && f.name.endsWith(".json")
        }?.sortedByDescending { it.lastModified() }.orEmpty()
        return files.map { f ->
            val parsed = try {
                store.parseImport(f.readText(Charsets.UTF_8))
            } catch (_: Exception) {
                null
            }
            UpdateBackupItem(
                fileName = f.name,
                filePath = f.absolutePath,
                createdAtMillis = f.lastModified(),
                sizeBytes = f.length(),
                txnCount = parsed?.txns?.size ?: -1,
                trashCount = parsed?.trash?.size ?: -1,
                giftCount = parsed?.giftRecords?.size ?: -1,
                sha256 = try { GitHubUpdateClient.sha256File(f) } catch (_: Exception) { "" },
            )
        }
    }

    fun readBackupText(context: Context, fileName: String): String {
        if (fileName.contains('/') || fileName.contains('\\') || !fileName.startsWith("ledger_before_update_")) {
            throw UpdateException("非法的备份文件名")
        }
        val f = File(backupDir(context), fileName)
        if (!f.exists()) throw UpdateException("备份文件已不存在，可能已被清理")
        val text = f.readText(Charsets.UTF_8)
        if (LedgerStore(context).parseImport(text) == null) throw UpdateException("备份文件已损坏或格式不正确，无法恢复")
        return text
    }

    fun deleteBackup(context: Context, fileName: String): Boolean {
        if (fileName.contains('/') || fileName.contains('\\')) return false
        val f = File(backupDir(context), fileName)
        return !f.exists() || f.delete()
    }

    private fun pruneOldBackups(context: Context) {
        val files = backupDir(context).listFiles { f ->
            f.isFile && f.name.startsWith("ledger_before_update_") && f.name.endsWith(".json")
        }?.sortedByDescending { it.lastModified() }.orEmpty()
        files.drop(MAX_BACKUPS).forEach { it.delete() }
    }

    /**
     * 若待更新标记存在且本机已升级到不低于目标版本的新版本号，消费该标记并返回本次结果（只提示一次）。
     */
    fun consumeCompletedUpdateIfNeeded(
        context: Context,
        currentVersionCode: Long,
        loadFailed: Boolean,
    ): UpdateCompletionInfo? {
        val p = prefs(context)
        val targetVc = p.getLong(KEY_TARGET_VC, 0L)
        val oldVc = p.getLong(KEY_OLD_VC, 0L)
        if (targetVc <= 0L || oldVc <= 0L) return null
        val createdAt = p.getLong(KEY_CREATED_AT, 0L)
        if (createdAt > 0L && System.currentTimeMillis() - createdAt > PENDING_TTL_MS && currentVersionCode < targetVc) {
            clearPending(context)
            return null
        }
        if (currentVersionCode >= targetVc && currentVersionCode > oldVc) {
            val backupName = p.getString(KEY_BACKUP_NAME, "").orEmpty()
            val backupExists = backupName.isNotEmpty() && File(backupDir(context), backupName).exists()
            clearPending(context)
            return UpdateCompletionInfo(
                targetVersionCode = currentVersionCode,
                targetVersionName = GitHubUpdateClient.currentVersionName(context),
                backupFileName = backupName,
                backupExists = backupExists,
                loadFailed = loadFailed,
            )
        }
        return null
    }

    fun clearPending(context: Context) {
        prefs(context).edit()
            .remove(KEY_OLD_VC)
            .remove(KEY_TARGET_VC)
            .remove(KEY_BACKUP_NAME)
            .remove(KEY_BACKUP_SHA)
            .remove(KEY_CREATED_AT)
            .commit()
    }
}
