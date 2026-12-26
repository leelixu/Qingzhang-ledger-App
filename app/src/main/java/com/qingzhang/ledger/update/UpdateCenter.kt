package com.qingzhang.ledger.update

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 进程内在线更新状态机：下载期间即使离开在线更新页，下载仍在应用进程内继续，返回时进度自动恢复显示。
 */
object UpdateCenter {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var activeJob: Job? = null
    private var currentCancelFlag = AtomicBoolean(false)

    var state by mutableStateOf(UpdateState())
        private set

    private fun ensureContextInfo(context: Context) {
        val vc = GitHubUpdateClient.currentVersionCode(context)
        val vn = GitHubUpdateClient.currentVersionName(context)
        if (state.currentVersionCode != vc || state.currentVersionName != vn) {
            state = state.copy(currentVersionCode = vc, currentVersionName = vn)
        }
    }

    fun onScreenEnter(context: Context) {
        ensureContextInfo(context)
        // 清理上次异常退出残留的临时分片；无任何进行中任务时尝试找回已验证的本地安装包
        if (state.phase != UpdatePhase.DOWNLOADING) {
            val dir = java.io.File(context.filesDir, "updates")
            dir.listFiles { f -> f.name.endsWith(".part") }?.forEach { it.delete() }
        }
        if (state.phase == UpdatePhase.IDLE) {
            scope.launch {
                val cached = withContext(Dispatchers.IO) {
                    GitHubUpdateClient.findCachedVerifiedApk(context)
                }
                if (state.phase == UpdatePhase.IDLE && cached != null) {
                    state = state.copy(
                        phase = UpdatePhase.READY_TO_INSTALL,
                        downloaded = cached,
                        message = "检测到之前已下载并通过校验的安装包，无需重新下载即可备份并安装。",
                    )
                }
            }
        }
    }

    fun check(context: Context) {
        if (state.phase == UpdatePhase.CHECKING || state.phase == UpdatePhase.DOWNLOADING) return
        ensureContextInfo(context)
        activeJob = scope.launch {
            state = state.copy(phase = UpdatePhase.CHECKING, message = "正在连接 GitHub 查询最新正式 Release…")
            try {
                val remote = withContext(Dispatchers.IO) { GitHubUpdateClient.fetchLatestRelease(context) }
                ensureContextInfo(context)
                if (GitHubUpdateClient.isRemoteNewer(remote, state.currentVersionName)) {
                    state = state.copy(
                        phase = UpdatePhase.NEW_VERSION,
                        remote = remote,
                        downloaded = null,
                        progress = 0f,
                        downloadedBytes = 0L,
                        totalBytes = remote.assetSize,
                        message = "发现新版本 ${remote.tagName}，可下载安装包。",
                    )
                } else {
                    state = state.copy(
                        phase = UpdatePhase.UP_TO_DATE,
                        remote = remote,
                        downloaded = null,
                        progress = 0f,
                        message = "当前已是最新版本（远端最新正式标签 ${remote.tagName}）。",
                    )
                }
            } catch (e: UpdateException) {
                state = state.copy(phase = UpdatePhase.ERROR, message = e.message ?: "检查更新失败")
            } catch (e: Exception) {
                state = state.copy(phase = UpdatePhase.ERROR, message = "检查更新失败：${e.message ?: "未知错误"}")
            }
        }
    }

    fun download(context: Context) {
        val remote = state.remote ?: return
        if (state.phase == UpdatePhase.DOWNLOADING) return
        val flag = AtomicBoolean(false)
        currentCancelFlag = flag
        activeJob = scope.launch {
            state = state.copy(
                phase = UpdatePhase.DOWNLOADING,
                progress = 0f,
                downloadedBytes = 0L,
                totalBytes = remote.assetSize,
                downloaded = null,
                message = "正在下载正式版安装包，请勿删除应用数据…",
            )
            var lastReport = 0L
            try {
                val result = withContext(Dispatchers.IO) {
                    GitHubUpdateClient.downloadAndVerify(context, remote, flag) { done, total ->
                        val now = System.currentTimeMillis()
                        if (now - lastReport >= 150L || done == total) {
                            lastReport = now
                            scope.launch {
                                if (flag === currentCancelFlag && state.phase == UpdatePhase.DOWNLOADING) {
                                    val p = if (total > 0L) (done.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
                                    state = state.copy(progress = p, downloadedBytes = done, totalBytes = total)
                                }
                            }
                        }
                    }
                }
                state = state.copy(
                    phase = UpdatePhase.READY_TO_INSTALL,
                    downloaded = result,
                    progress = 1f,
                    downloadedBytes = result.sizeBytes,
                    totalBytes = result.sizeBytes,
                    message = "安装包已下载并通过包名、versionCode 与签名证书校验。",
                )
            } catch (e: GitHubUpdateClient.DownloadCancelledException) {
                state = state.copy(
                    phase = if (remote.versionName.isNotBlank() && state.currentVersionCode > 0) UpdatePhase.NEW_VERSION else UpdatePhase.IDLE,
                    progress = 0f,
                    downloadedBytes = 0L,
                    downloaded = null,
                    message = "已取消下载，临时文件已清理。",
                )
            } catch (e: UpdateException) {
                state = state.copy(phase = UpdatePhase.ERROR, downloaded = null, message = e.message ?: "下载失败")
            } catch (e: Exception) {
                if (flag.get()) {
                    state = state.copy(phase = UpdatePhase.NEW_VERSION, message = "已取消下载")
                } else {
                    state = state.copy(phase = UpdatePhase.ERROR, downloaded = null, message = e.message ?: "下载异常")
                }
            }
        }
    }

    fun cancelDownload() {
        if (state.phase != UpdatePhase.DOWNLOADING) return
        currentCancelFlag.set(true)
        GitHubUpdateClient.cancelActiveDownload()
        state = state.copy(message = "正在取消下载并清理临时文件…")
    }

    fun markInstallLaunched(context: Context) {
        ensureContextInfo(context)
        state = state.copy(
            phase = UpdatePhase.INSTALLING_LAUNCHED,
            message = "已调起系统安装器。请在系统安装页点击「更新 / 安装」，切勿选择卸载旧版本。",
        )
    }

    /** 从系统权限设置页或系统安装页回到本页时刷新状态 */
    fun onReturnedFromExternalActivity(context: Context) {
        ensureContextInfo(context)
        if (state.phase == UpdatePhase.INSTALLING_LAUNCHED) {
            val downloaded = state.downloaded
            if (downloaded == null || state.currentVersionCode < downloaded.versionCode) {
                state = state.copy(
                    phase = UpdatePhase.READY_TO_INSTALL,
                    message = "返回了轻账，当前仍是旧版本（可能取消或未确认安装）。安装包与账本均正常，可重新点击安装。",
                )
            }
        }
    }

    fun resetToIdle(context: Context) {
        if (state.phase == UpdatePhase.DOWNLOADING || state.phase == UpdatePhase.CHECKING) return
        ensureContextInfo(context)
        state.downloaded?.let { java.io.File(it.filePath).delete() }
        state = state.copy(
            phase = UpdatePhase.IDLE,
            remote = null,
            downloaded = null,
            progress = 0f,
            downloadedBytes = 0L,
            totalBytes = 0L,
            message = "",
        )
    }
}
