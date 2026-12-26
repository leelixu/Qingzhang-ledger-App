package com.qingzhang.ledger.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.qingzhang.ledger.AppViewModel
import com.qingzhang.ledger.BuildConfig
import com.qingzhang.ledger.update.DownloadedPackage
import com.qingzhang.ledger.update.GitHubUpdateClient
import com.qingzhang.ledger.update.UpdateBackupItem
import com.qingzhang.ledger.update.UpdateBackupManager
import com.qingzhang.ledger.update.UpdateCenter
import com.qingzhang.ledger.update.UpdateException
import com.qingzhang.ledger.update.UpdatePhase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun OnlineUpdateScreen(vm: AppViewModel, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val activity = ctx as? Activity
    val scope = rememberCoroutineScope()
    val st = UpdateCenter.state
    var installPermissionGranted by remember {
        mutableStateOf(GitHubUpdateClient.canRequestPackageInstalls(ctx))
    }
    var backups by remember { mutableStateOf<List<UpdateBackupItem>>(emptyList()) }
    var busyBackup by remember { mutableStateOf(false) }
    var permissionDialog by remember { mutableStateOf(false) }
    var restoreCandidate by remember { mutableStateOf<UpdateBackupItem?>(null) }
    var deleteCandidate by remember { mutableStateOf<UpdateBackupItem?>(null) }

    fun refreshBackups() {
        scope.launch {
            val list = withContext(Dispatchers.IO) { UpdateBackupManager.listBackups(ctx) }
            backups = list
        }
    }

    LaunchedEffect(Unit) {
        UpdateCenter.onScreenEnter(ctx)
        refreshBackups()
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                installPermissionGranted = GitHubUpdateClient.canRequestPackageInstalls(ctx)
                UpdateCenter.onReturnedFromExternalActivity(ctx)
                refreshBackups()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun toast(msg: String) = Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()

    fun openInstallPermissionSettings() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val intent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${ctx.packageName}"),
                )
                activity?.startActivity(intent) ?: ctx.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } else {
                toast("当前系统版本无需单独开启此权限")
            }
        } catch (e: Exception) {
            toast("无法直接打开权限页，请到手机「设置 → 应用管理 → 轻账 → 安装未知应用」手动开启")
        }
    }

    fun launchInstaller(pkg: DownloadedPackage) {
        val hostActivity = activity ?: throw UpdateException("当前页面上下文异常，请返回设置重新进入在线更新")
        try {
            val authority = "${ctx.packageName}.fileprovider"
            val uri = FileProvider.getUriForFile(ctx, authority, File(pkg.filePath))
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            hostActivity.startActivity(intent)
            UpdateCenter.markInstallLaunched(ctx)
        } catch (e: ActivityNotFoundException) {
            throw UpdateException("系统中找不到可处理 APK 的安装器，请重启手机或检查系统组件")
        } catch (e: UpdateException) {
            throw e
        } catch (e: Exception) {
            throw UpdateException("调起系统安装器失败：${e.message ?: "未知错误"}（账本备份已保留）")
        }
    }

    fun backupAndInstall(pkg: DownloadedPackage) {
        if (busyBackup) return
        busyBackup = true
        scope.launch {
            try {
                val backup = withContext(Dispatchers.IO) {
                    UpdateBackupManager.createBackupBeforeInstall(ctx, vm.data.value, pkg.versionCode)
                }
                refreshBackups()
                toast("更新前账本已备份（${backup.txnCount} 笔流水），开始安装准备")
                installPermissionGranted = GitHubUpdateClient.canRequestPackageInstalls(ctx)
                if (!installPermissionGranted) {
                    permissionDialog = true
                } else {
                    launchInstaller(pkg)
                }
            } catch (e: UpdateException) {
                toast(e.message ?: "安装准备失败")
            } catch (e: Exception) {
                toast(e.message ?: "安装准备异常")
            } finally {
                busyBackup = false
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Bg),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            BackHeader(title = "在线更新", onBack = onBack)
        }

        item {
            QCard(padding = 16.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("当前版本", color = TextDimC, fontSize = 12.sp)
                        Spacer(Modifier.height(4.dp))
                        Text("v${st.currentVersionName} (${st.currentVersionCode})", color = TextMainC, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(PrimaryC.copy(alpha = 0.12f))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Text("正式版渠道", color = PrimaryC, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("更新来源", color = TextDimC, fontSize = 12.sp)
                Spacer(Modifier.height(4.dp))
                Text(
                    if (BuildConfig.UPDATE_API_URL.contains("github.com/repos/")) {
                        "github.com/leelixu/Qingzhang-ledger-App（GitHub Releases）"
                    } else {
                        "测试更新源：${BuildConfig.UPDATE_API_URL}"
                    },
                    color = TextMainC,
                    fontSize = 13.sp,
                )
                Text(
                    "只识别已正式发布的 Release（Draft 与 Pre-release 不计入），需附签名正式版 APK。",
                    color = TextFaintC,
                    fontSize = 11.sp,
                    lineHeight = 17.sp,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }

        item {
            QCard(padding = 16.dp) {
                Text("更新状态", color = TextDimC, fontSize = 12.sp)
                Spacer(Modifier.height(6.dp))
                val statusTitle = when (st.phase) {
                    UpdatePhase.IDLE -> "尚未检查更新"
                    UpdatePhase.CHECKING -> "正在检查更新"
                    UpdatePhase.UP_TO_DATE -> "已是最新版本"
                    UpdatePhase.NEW_VERSION -> "发现新版本 ${st.remote?.tagName.orEmpty()}"
                    UpdatePhase.DOWNLOADING -> "正在下载安装包"
                    UpdatePhase.READY_TO_INSTALL -> "安装包已就绪"
                    UpdatePhase.INSTALLING_LAUNCHED -> "等待系统安装"
                    UpdatePhase.ERROR -> "操作未完成"
                }
                val statusColor = when (st.phase) {
                    UpdatePhase.UP_TO_DATE, UpdatePhase.READY_TO_INSTALL -> GreenC
                    UpdatePhase.NEW_VERSION -> PrimaryC
                    UpdatePhase.ERROR -> RedC
                    else -> TextMainC
                }
                Text(statusTitle, color = statusColor, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                if (st.message.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(st.message, color = TextDimC, fontSize = 13.sp, lineHeight = 19.sp)
                }

                if (st.phase == UpdatePhase.DOWNLOADING) {
                    Spacer(Modifier.height(12.dp))
                    LinearProgressIndicator(
                        progress = { st.progress.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(6.dp)),
                        color = PrimaryC,
                        trackColor = Surface2C,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (st.totalBytes > 0L) {
                            "${(st.progress * 100).toInt()}% · ${GitHubUpdateClient.formatMb(st.downloadedBytes)} / ${GitHubUpdateClient.formatMb(st.totalBytes)}"
                        } else {
                            "已下载 ${GitHubUpdateClient.formatMb(st.downloadedBytes)}"
                        },
                        color = TextDimC,
                        fontSize = 12.sp,
                    )
                }

                st.remote?.let { r ->
                    if (st.phase in listOf(UpdatePhase.NEW_VERSION, UpdatePhase.READY_TO_INSTALL, UpdatePhase.INSTALLING_LAUNCHED, UpdatePhase.DOWNLOADING)) {
                        Spacer(Modifier.height(12.dp))
                        Column(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Surface2C).padding(12.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("版本 ${r.tagName}", color = TextMainC, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                if (r.publishedAt != "未知") Text(r.publishedAt, color = TextDimC, fontSize = 11.sp)
                            }
                            if (r.pageUrl.startsWith("https://")) {
                                Text(
                                    "在 GitHub 查看此 Release ›",
                                    color = PrimaryC,
                                    fontSize = 12.sp,
                                    modifier = Modifier.clickable {
                                        try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(r.pageUrl))) } catch (_: Exception) {}
                                    }.padding(top = 6.dp),
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Text("更新内容", color = TextDimC, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                r.notes.ifBlank { "该版本未填写更新说明（安装包内已校验真实 versionCode）。" },
                                color = TextMainC,
                                fontSize = 13.sp,
                                lineHeight = 19.sp,
                            )
                        }
                    }
                }

                st.downloaded?.let { pkg ->
                    Spacer(Modifier.height(10.dp))
                    Text("APK versionCode：${pkg.versionCode} · 大小 ${GitHubUpdateClient.formatMb(pkg.sizeBytes)}", color = TextDimC, fontSize = 12.sp)
                    Text("SHA-256：${pkg.sha256.take(20)}…", color = TextFaintC, fontSize = 11.sp)
                }

                Spacer(Modifier.height(14.dp))
                when (st.phase) {
                    UpdatePhase.CHECKING -> QButton(text = "正在检查…", onClick = {}, enabled = false, modifier = Modifier.fillMaxWidth())
                    UpdatePhase.DOWNLOADING -> QButton(
                        text = "取消下载",
                        onClick = { UpdateCenter.cancelDownload() },
                        modifier = Modifier.fillMaxWidth(),
                        bg = Surface3C,
                        fg = TextMainC,
                    )
                    UpdatePhase.NEW_VERSION, UpdatePhase.UP_TO_DATE -> {
                        QButton(
                            text = "下载更新 ${st.remote?.tagName.orEmpty()}",
                            onClick = { UpdateCenter.download(ctx) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(8.dp))
                        QButton(
                            text = "重新检查",
                            onClick = { UpdateCenter.check(ctx) },
                            modifier = Modifier.fillMaxWidth(),
                            bg = Surface2C,
                            fg = TextMainC,
                        )
                    }
                    UpdatePhase.READY_TO_INSTALL -> {
                        val pkg = st.downloaded
                        QButton(
                            text = if (busyBackup) "正在备份账本…" else if (installPermissionGranted) "备份并安装" else "备份并授权安装",
                            onClick = { if (pkg != null) backupAndInstall(pkg) },
                            enabled = pkg != null && !busyBackup,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (!installPermissionGranted) {
                            Spacer(Modifier.height(5.dp))
                            Text("首次安装需开启轻账的「安装未知应用」权限，返回后再次点击即可", color = TextDimC, fontSize = 11.sp)
                        }
                        Spacer(Modifier.height(8.dp))
                        QButton(
                            text = "重新检查 / 重新下载",
                            onClick = { UpdateCenter.resetToIdle(ctx) },
                            modifier = Modifier.fillMaxWidth(),
                            bg = Surface2C,
                            fg = TextMainC,
                        )
                    }
                    UpdatePhase.INSTALLING_LAUNCHED -> {
                        val pkg = st.downloaded
                        QButton(
                            text = "再次打开系统安装器",
                            onClick = { if (pkg != null) backupAndInstall(pkg) },
                            enabled = pkg != null && !busyBackup,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    UpdatePhase.ERROR -> {
                        if (st.remote != null) {
                            QButton(text = "重试下载", onClick = { UpdateCenter.download(ctx) }, modifier = Modifier.fillMaxWidth())
                            Spacer(Modifier.height(8.dp))
                        }
                        QButton(
                            text = "重新检查更新",
                            onClick = { UpdateCenter.check(ctx) },
                            modifier = Modifier.fillMaxWidth(),
                            bg = if (st.remote != null) Surface2C else PrimaryC,
                            fg = if (st.remote != null) TextMainC else OnPrimaryC,
                        )
                    }
                    UpdatePhase.IDLE -> {
                        QButton(text = "检查更新", onClick = { UpdateCenter.check(ctx) }, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }

        item {
            QCard(padding = 16.dp) {
                Text("更新安全与账本保护", color = TextMainC, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Text(
                    "1. 同包名、同签名、更高 versionCode 覆盖安装时，Android 会自动保留本地 ledger.json；更新后 App 重启会自动重新加载全部账本和人情簿。\n" +
                        "2. 每次调起系统安装器前，都会先把当前账本额外备份到应用私有目录 update_backups/ 并写入校验哈希（保留最近 5 份）。\n" +
                        "3. 安装前会核对包名、真实 versionCode、SHA-256（若 GitHub 提供）和签名证书；签名不符直接拦截。\n" +
                        "4. 千万不要先卸载旧版再安装：卸载会清除应用私有数据。ColorOS 系统安装页如出现安全确认，请核对为本人签名后选择继续安装。",
                    color = TextDimC,
                    fontSize = 12.sp,
                    lineHeight = 19.sp,
                )
            }
        }

        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 2.dp)) {
                Text("更新前本地备份", color = TextMainC, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Text(
                    "刷新（${backups.size}/5）",
                    color = PrimaryC,
                    fontSize = 13.sp,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { refreshBackups() }.padding(6.dp),
                )
            }
        }

        if (backups.isEmpty()) {
            item {
                QCard(padding = 16.dp) {
                    Text("还没有更新前自动备份。点击上方「备份并安装」时会自动生成；这里也可手动恢复某一份快照。", color = TextDimC, fontSize = 12.sp, lineHeight = 19.sp)
                }
            }
        } else {
            items(items = backups, key = { it.fileName }) { item ->
                val dateText = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date(item.createdAtMillis))
                QCard(padding = 14.dp) {
                    Text(dateText, color = TextMainC, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        if (item.txnCount >= 0) {
                            "日常流水 ${item.txnCount} 笔 · 回收站 ${item.trashCount} 笔 · 人情簿 ${item.giftCount} 笔 · ${item.sizeBytes / 1024} KB"
                        } else {
                            "备份文件解析异常 · ${item.sizeBytes / 1024} KB"
                        },
                        color = TextDimC,
                        fontSize = 12.sp,
                    )
                    Text(item.fileName, color = TextFaintC, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                        Text(
                            "恢复此备份",
                            color = PrimaryC,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { restoreCandidate = item }.padding(horizontal = 4.dp, vertical = 6.dp),
                        )
                        Text(
                            "删除备份",
                            color = RedC,
                            fontSize = 13.sp,
                            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { deleteCandidate = item }.padding(horizontal = 4.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }
    }

    if (permissionDialog) {
        AlertDialog(
            onDismissRequest = { permissionDialog = false },
            containerColor = SurfaceC,
            title = { Text("需要开启「安装未知应用」", color = TextMainC) },
            text = {
                Text(
                    "更新前账本备份已经做好。Android / ColorOS 要求首次通过应用安装 APK 时单独授权轻账「安装未知应用」。\n\n点击下方「去开启权限」，在系统页面打开允许开关后按返回键回到轻账，再次点击「备份并安装」即可。",
                    color = TextDimC,
                    fontSize = 14.sp,
                    lineHeight = 21.sp,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    permissionDialog = false
                    openInstallPermissionSettings()
                }) { Text("去开启权限", color = PrimaryC) }
            },
            dismissButton = {
                TextButton(onClick = { permissionDialog = false }) { Text("稍后", color = TextDimC) }
            },
        )
    }

    restoreCandidate?.let { item ->
        AlertDialog(
            onDismissRequest = { restoreCandidate = null },
            containerColor = SurfaceC,
            title = { Text("恢复更新前本地备份？", color = TextMainC) },
            text = {
                Text(
                    "备份时间：${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date(item.createdAtMillis))}\n" +
                        "备份内容：日常流水 ${item.txnCount} 笔、人情簿 ${item.giftCount} 笔。\n\n" +
                        "恢复后将以这份备份替换当前内存中的账本（会恢复备份时的配色），现有账本会自动另存到 ledger.before-import.json。确定继续吗？",
                    color = TextDimC,
                    fontSize = 14.sp,
                    lineHeight = 21.sp,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val chosen = item
                    restoreCandidate = null
                    scope.launch {
                        try {
                            val text = withContext(Dispatchers.IO) { UpdateBackupManager.readBackupText(ctx, chosen.fileName) }
                            val err = vm.restoreLocalBackup(text)
                            toast(err ?: "已从本地备份恢复账本")
                        } catch (e: Exception) {
                            toast(e.message ?: "恢复备份失败")
                        }
                    }
                }) { Text("确认恢复", color = PrimaryC) }
            },
            dismissButton = {
                TextButton(onClick = { restoreCandidate = null }) { Text("取消", color = TextDimC) }
            },
        )
    }

    deleteCandidate?.let { item ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            containerColor = SurfaceC,
            title = { Text("删除这份更新备份？", color = TextMainC) },
            text = { Text("只删除这份额外的更新前快照，不影响当前正在使用的账本。", color = TextDimC) },
            confirmButton = {
                TextButton(onClick = {
                    UpdateBackupManager.deleteBackup(ctx, item.fileName)
                    deleteCandidate = null
                    refreshBackups()
                    toast("已删除备份快照")
                }) { Text("删除", color = RedC) }
            },
            dismissButton = {
                TextButton(onClick = { deleteCandidate = null }) { Text("取消", color = TextDimC) }
            },
        )
    }
}
