package com.qingzhang.ledger.ui

import android.widget.Toast
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.qingzhang.ledger.AppViewModel
import com.qingzhang.ledger.update.GitHubUpdateClient
import com.qingzhang.ledger.update.UpdateBackupManager
import com.qingzhang.ledger.update.UpdateCompletionInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 覆盖更新完成后首次启动时，在主界面或任意路由之上显示一次账本重新加载结果。
 */
@Composable
fun UpdateCompletionHost(vm: AppViewModel, onOpenUpdateScreen: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var info by remember { mutableStateOf<UpdateCompletionInfo?>(null) }
    var restoring by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        info = withContext(Dispatchers.IO) {
            UpdateBackupManager.consumeCompletedUpdateIfNeeded(
                context = ctx,
                currentVersionCode = GitHubUpdateClient.currentVersionCode(ctx),
                loadFailed = vm.ledgerLoadFailed,
            )
        }
    }

    info?.let { result ->
        AlertDialog(
            onDismissRequest = {
                // 加载异常时不允许点空白轻易关掉，正常情况可直接进入轻账
                if (!result.loadFailed) info = null
            },
            containerColor = SurfaceC,
            title = {
                Text(
                    if (result.loadFailed) "更新后账本加载异常" else "已更新到 v${result.targetVersionName}",
                    color = if (result.loadFailed) RedC else GreenC,
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                val d = vm.data.value
                if (result.loadFailed) {
                    Text(
                        "新版本已安装，但检测到本地 ledger.json 解析失败，当前临时回退到了默认账本（尚未自动覆盖原始文件）。\n\n为避免后续记账覆盖，请立即使用更新前自动备份恢复（${if (result.backupExists) result.backupFileName else "原备份文件缺失，请在在线更新页检查其它备份"}）。",
                        color = TextDimC,
                        fontSize = 14.sp,
                    )
                } else {
                    Text(
                        "系统已完成覆盖安装，本地账本已自动重新加载：\n\n日常流水：${d.txns.size} 笔\n回收站：${d.trash.size} 笔\n人情簿：${d.giftRecords.size} 笔\n\n更新前备份已保留在「在线更新」页面，可在需要时手动恢复。",
                        color = TextDimC,
                        fontSize = 14.sp,
                    )
                }
            },
            confirmButton = {
                if (result.loadFailed) {
                    TextButton(
                        enabled = !restoring && result.backupExists,
                        onClick = {
                            restoring = true
                            scope.launch {
                                try {
                                    val text = withContext(Dispatchers.IO) {
                                        UpdateBackupManager.readBackupText(ctx, result.backupFileName)
                                    }
                                    val err = vm.restoreLocalBackup(text)
                                    restoring = false
                                    Toast.makeText(ctx, err ?: "已从更新前备份恢复账本", Toast.LENGTH_LONG).show()
                                    if (err == null) info = null
                                } catch (e: Exception) {
                                    restoring = false
                                    Toast.makeText(ctx, e.message ?: "恢复失败", Toast.LENGTH_LONG).show()
                                }
                            }
                        },
                    ) { Text(if (restoring) "恢复中…" else "从更新前备份恢复", color = PrimaryC) }
                } else {
                    TextButton(onClick = { info = null }) { Text("进入轻账", color = PrimaryC) }
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    info = null
                    onOpenUpdateScreen()
                }) { Text(if (result.loadFailed) "到在线更新页处理" else "查看备份", color = TextDimC) }
            },
        )
    }
}
