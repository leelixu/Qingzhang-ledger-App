package com.qingzhang.ledger.update

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import com.qingzhang.ledger.BuildConfig
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.concurrent.atomic.AtomicBoolean

object GitHubUpdateClient {
    private val hexShaRegex = Regex("^[0-9a-fA-F]{64}$")
    @Volatile private var activeDownloadConnection: HttpURLConnection? = null

    fun cancelActiveDownload() {
        currentCancelFlagDisconnect()
    }

    private fun currentCancelFlagDisconnect() {
        try { activeDownloadConnection?.disconnect() } catch (_: Exception) {}
    }

    class DownloadCancelledException : Exception("已取消下载")

    fun currentVersionCode(context: Context): Long {
        val pi = context.packageManager.getPackageInfo(context.packageName, 0)
        return if (Build.VERSION.SDK_INT >= 28) pi.longVersionCode else pi.versionCode.toLong()
    }

    fun currentVersionName(context: Context): String =
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: BuildConfig.VERSION_NAME

    fun isUrlAllowed(url: String): Boolean {
        val uri = android.net.Uri.parse(url)
        if (uri.scheme.equals("https", ignoreCase = true) && !uri.host.isNullOrBlank()) return true
        if (BuildConfig.DEBUG && uri.scheme.equals("http", ignoreCase = true)) {
            return uri.host in setOf("10.0.2.2", "127.0.0.1", "localhost")
        }
        return false
    }

    /** 解析 Tag（如 v0.4.3）中的 X.Y.Z 数字版本号；无法识别时返回 null */
    fun parseTagVersion(tag: String): List<Int>? {
        val core = tag.trim().removePrefix("v").removePrefix("V").substringBefore('-').substringBefore('+')
        val parts = core.split('.')
        if (parts.isEmpty() || parts.size > 4) return null
        return parts.map { p -> if (p.all(Char::isDigit) && p.isNotEmpty()) p.toIntOrNull() else null }.let { list ->
            if (list.all { it != null }) list.filterNotNull() else null
        }
    }

    fun compareVersionLists(a: List<Int>, b: List<Int>): Int {
        val n = maxOf(a.size, b.size)
        for (i in 0 until n) {
            val diff = a.getOrElse(i) { 0 }.compareTo(b.getOrElse(i) { 0 })
            if (diff != 0) return diff
        }
        return 0
    }

    /** 拉取 GitHub /releases/latest；返回 RemoteRelease（调用方比较是否比当前版本新） */
    fun fetchLatestRelease(context: Context): RemoteRelease {
        val apiUrl = BuildConfig.UPDATE_API_URL
        if (!isUrlAllowed(apiUrl)) throw UpdateException("更新源地址不安全：只允许 HTTPS")
        val body = openGetAndReadText(apiUrl, "application/vnd.github+json")
        val root = try {
            JSONObject(body)
        } catch (_: Exception) {
            throw UpdateException("GitHub 返回的数据格式不正确，请稍后重试")
        }
        val tag = root.optString("tag_name", "").trim()
        if (tag.isEmpty()) throw UpdateException("最新 Release 缺少 tag_name，无法判断版本")
        val verParts = parseTagVersion(tag)
            ?: throw UpdateException("Release 标签「$tag」不是标准版本格式，请使用类似 v0.4.3 的标签")

        val assets = root.optJSONArray("assets") ?: JSONArray()
        val apkAssets = mutableListOf<JSONObject>()
        for (i in 0 until assets.length()) {
            val obj = assets.optJSONObject(i) ?: continue
            if (obj.optString("name", "").lowercase().endsWith(".apk")) apkAssets += obj
        }
        if (apkAssets.isEmpty()) {
            throw UpdateException("最新 Release「$tag」没有上传 APK 附件，请先在 GitHub 上传正式版安装包")
        }
        // 用户规范为每次只放 1 个 APK；若误放多个，优先选文件名含 release 的，再按名称排序，且下载后会校验包名
        val apk = apkAssets.sortedWith(
            compareBy<JSONObject> { if (it.optString("name").lowercase().contains("release")) 0 else 1 }
                .thenBy { it.optString("name") }
        ).first()
        val assetUrl = apk.optString("browser_download_url", "").trim()
        if (!isUrlAllowed(assetUrl)) throw UpdateException("Release 的 APK 下载地址无效或不是 HTTPS")
        val rawDigest = apk.optString("digest", "").trim().removePrefix("sha256:")
        val digest = if (hexShaRegex.matches(rawDigest)) rawDigest.lowercase() else null
        val publishedRaw = root.optString("published_at", "").ifBlank { root.optString("created_at", "") }

        return RemoteRelease(
            tagName = tag,
            versionName = verParts.joinToString("."),
            notes = root.optString("body", "").trim(),
            publishedAt = formatPublishedAt(publishedRaw),
            pageUrl = root.optString("html_url", ""),
            assetName = apk.optString("name", "qingzhang-release.apk"),
            assetUrl = assetUrl,
            assetSize = apk.optLong("size", 0L).coerceAtLeast(0L),
            digestSha256 = digest,
        )
    }

    fun isRemoteNewer(release: RemoteRelease, currentVersionName: String): Boolean {
        val remote = parseTagVersion(release.tagName) ?: return false
        val local = currentVersionName.substringBefore('-').split('.').mapNotNull { it.toIntOrNull() }
        if (local.isEmpty()) return true
        return compareVersionLists(remote, local) > 0
    }

    fun downloadAndVerify(
        context: Context,
        release: RemoteRelease,
        cancelFlag: AtomicBoolean,
        onProgress: (downloaded: Long, total: Long) -> Unit,
    ): DownloadedPackage {
        val dir = File(context.filesDir, "updates").apply { if (!exists()) mkdirs() }
        dir.listFiles { f -> f.name.endsWith(".part") }?.forEach { it.delete() }
        val safeVer = release.versionName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val target = File(dir, "qingzhang_update_$safeVer.apk")
        val partial = File(dir, "${target.name}.part")
        if (partial.exists()) partial.delete()
        if (target.exists()) target.delete()

        var conn: HttpURLConnection? = null
        try {
            conn = openGetConnection(release.assetUrl, "application/octet-stream")
            activeDownloadConnection = conn
            val headerLen = conn.contentLengthLong
            val total = if (headerLen > 0L) headerLen else release.assetSize
            if (total > 0L && dir.usableSpace > 0L && dir.usableSpace < total + total / 2L) {
                throw UpdateException("本机剩余存储空间不足，请清理空间后再下载（约需 ${formatMb(total * 2L)}）")
            }
            conn.inputStream.use { input ->
                FileOutputStream(partial).use { output ->
                    val buf = ByteArray(64 * 1024)
                    var done = 0L
                    while (true) {
                        if (cancelFlag.get() || Thread.currentThread().isInterrupted) throw DownloadCancelledException()
                        val n = input.read(buf)
                        if (n < 0) break
                        output.write(buf, 0, n)
                        done += n
                        onProgress(done, total)
                    }
                    output.flush()
                }
            }
            if (target.exists()) target.delete()
            if (!partial.renameTo(target)) {
                partial.copyTo(target, overwrite = true)
                partial.delete()
            }
            val verified = inspectVerifiedApk(
                context = context,
                file = target,
                expectedSize = release.assetSize,
                expectedSha256 = release.digestSha256,
            )
            if (verified.versionName != release.versionName) {
                target.delete()
                throw UpdateException("Release Tag 版本 ${release.versionName} 与 APK 内部 versionName ${verified.versionName} 不一致，已阻止安装。请保持 v版本名 标签与 build.gradle 的 versionName 相同。")
            }
            // 只保留刚验证成功的安装包，清理旧安装包
            dir.listFiles { f -> f.name.startsWith("qingzhang_update_") && f.extension == "apk" }?.forEach {
                if (it.absolutePath != verified.filePath) it.delete()
            }
            return verified
        } catch (e: DownloadCancelledException) {
            partial.delete()
            target.delete()
            throw e
        } catch (e: UpdateException) {
            partial.delete()
            target.delete()
            throw e
        } catch (e: Exception) {
            partial.delete()
            target.delete()
            if (cancelFlag.get()) throw DownloadCancelledException()
            throw UpdateException("安装包下载或校验失败：${e.message ?: e.javaClass.simpleName}")
        } finally {
            activeDownloadConnection = null
            conn?.disconnect()
        }
    }

    /** 校验本地已下载 APK：大小（可选）、SHA-256（可选）、包名、versionCode 递增、签名证书一致 */
    fun inspectVerifiedApk(
        context: Context,
        file: File,
        expectedSize: Long = 0L,
        expectedSha256: String? = null,
    ): DownloadedPackage {
        if (!file.exists() || !file.isFile || file.length() <= 0L) {
            throw UpdateException("安装包文件不存在或为空，请重新下载")
        }
        if (expectedSize > 0L && file.length() != expectedSize) {
            throw UpdateException("安装包大小与 GitHub 记录不符（可能下载不完整），请重新下载")
        }
        val sha = sha256File(file)
        if (expectedSha256 != null && !sha.equals(expectedSha256, ignoreCase = true)) {
            throw UpdateException("安装包 SHA-256 校验不一致（文件可能被修改），已阻止安装")
        }

        val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else @Suppress("DEPRECATION") PackageManager.GET_SIGNATURES
        val pi = try {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageArchiveInfo(file.absolutePath, flags)
        } catch (_: Exception) {
            null
        } ?: throw UpdateException("下载的文件不是有效的 Android APK 安装包")

        val expectedPackage = context.packageName
        if (pi.packageName != expectedPackage) {
            throw UpdateException("安装包包名不匹配（期望 $expectedPackage，实际 ${pi.packageName}），请上传正式版 APK")
        }
        val remoteCode = if (Build.VERSION.SDK_INT >= 28) pi.longVersionCode else pi.versionCode.toLong()
        val localCode = currentVersionCode(context)
        if (remoteCode <= localCode) {
            throw UpdateException("APK 的 versionCode=$remoteCode 未大于当前已安装 versionCode=$localCode，请在 build.gradle 递增 versionCode 后重新构建上传")
        }

        val installedCerts = installedSigningDigests(context)
        val apkCerts = packageSigningDigests(pi)
        if (installedCerts.isEmpty() || apkCerts.isEmpty() || installedCerts != apkCerts) {
            throw UpdateException("安装包签名证书与当前已安装应用不一致（例如手机是 debug 包而上传的是 release 包），已阻止覆盖安装以保护数据")
        }

        val verName = pi.versionName ?: "未知"
        return DownloadedPackage(
            filePath = file.absolutePath,
            versionCode = remoteCode,
            versionName = verName,
            sizeBytes = file.length(),
            sha256 = sha,
        )
    }

    /** 查找本机已存在、通过校验且可升级的安装包（用于进程重启后无需重新下载直接安装） */
    fun findCachedVerifiedApk(context: Context): DownloadedPackage? {
        val dir = File(context.filesDir, "updates")
        val candidates = dir.listFiles { f -> f.name.startsWith("qingzhang_update_") && f.extension == "apk" }
            ?.sortedByDescending { it.lastModified() } ?: return null
        for (f in candidates) {
            try {
                return inspectVerifiedApk(context, f)
            } catch (_: Exception) {
                // 不符合升级条件（例如降级、签名不符或安装完成后版本已相等）就继续找下一个
            }
        }
        return null
    }

    fun canRequestPackageInstalls(context: Context): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()
    }

    fun sha256File(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { input ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    fun formatMb(bytes: Long): String = String.format(java.util.Locale.US, "%.1f MB", bytes / 1024.0 / 1024.0)

    private fun formatPublishedAt(raw: String): String {
        if (raw.isBlank()) return "未知"
        return try {
            val dt = Instant.parse(raw).atZone(ZoneId.systemDefault())
            dt.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
        } catch (_: Exception) {
            raw.take(16).replace('T', ' ')
        }
    }

    private fun installedSigningDigests(context: Context): Set<String> {
        val pi = context.packageManager.getPackageInfo(
            context.packageName,
            if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else @Suppress("DEPRECATION") PackageManager.GET_SIGNATURES,
        )
        return packageSigningDigests(pi)
    }

    private fun packageSigningDigests(pi: PackageInfo): Set<String> {
        val signatures = if (Build.VERSION.SDK_INT >= 28) {
            pi.signingInfo?.apkContentsSigners?.toList().orEmpty()
        } else {
            @Suppress("DEPRECATION")
            pi.signatures?.toList().orEmpty()
        }
        val mdName = "SHA-256"
        return signatures.map { sig ->
            MessageDigest.getInstance(mdName).digest(sig.toByteArray()).joinToString("") { "%02x".format(it) }
        }.toSet()
    }

    private fun openGetAndReadText(url: String, accept: String): String {
        val conn = openGetConnection(url, accept)
        try {
            val text = conn.inputStream.bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
            if (text.length > 2 * 1024 * 1024) throw UpdateException("GitHub 返回内容过大，无法解析")
            return text
        } finally {
            conn.disconnect()
        }
    }

    /** 手动处理 HTTPS 跳转（GitHub Release 附件会 302 跳转到 CDN），限制跳转次数和协议 */
    private fun openGetConnection(initialUrl: String, accept: String): HttpURLConnection {
        var current = initialUrl
        repeat(6) { hop ->
            if (!isUrlAllowed(current)) throw UpdateException("下载跳转到了非安全地址，已终止：$current")
            val conn = URL(current).openConnection() as HttpURLConnection
            conn.instanceFollowRedirects = false
            conn.connectTimeout = 15_000
            conn.readTimeout = 20_000
            conn.requestMethod = "GET"
            conn.setRequestProperty("User-Agent", "qingzhang-ledger-android/${BuildConfig.VERSION_NAME}")
            conn.setRequestProperty("Accept", accept)
            try {
                val code = conn.responseCode
                if (code in intArrayOf(301, 302, 303, 307, 308)) {
                    val location = conn.getHeaderField("Location") ?: throw UpdateException("更新源跳转缺少目标地址")
                    val next = URL(URL(current), location).toExternalForm()
                    conn.disconnect()
                    current = next
                    if (hop == 5) throw UpdateException("更新源跳转次数过多，请稍后重试")
                    return@repeat
                }
                if (code !in 200..299) {
                    val err = try {
                        conn.errorStream?.bufferedReader(StandardCharsets.UTF_8)?.use { it.readText().take(1000) }.orEmpty()
                    } catch (_: Exception) {
                        ""
                    }
                    val msg = parseGithubError(err)
                    conn.disconnect()
                    throw UpdateException(httpErrorMessage(code, msg))
                }
                return conn
            } catch (e: UpdateException) {
                try { conn.disconnect() } catch (_: Exception) {}
                throw e
            } catch (e: Exception) {
                try { conn.disconnect() } catch (_: Exception) {}
                throw UpdateException("网络连接失败：${e.message ?: "无法连接到 GitHub，请检查手机网络"}")
            }
        }
        throw UpdateException("更新请求失败，请稍后重试")
    }

    private fun parseGithubError(raw: String): String {
        if (raw.isBlank()) return ""
        return try {
            JSONObject(raw).optString("message", "").take(180)
        } catch (_: Exception) {
            raw.take(180)
        }
    }

    private fun httpErrorMessage(code: Int, detail: String): String {
        val clean = detail.replace('\n', ' ').trim()
        val suffix = if (clean.isEmpty() || clean.equals("Not Found", ignoreCase = true)) "" else "（$clean）"
        return when (code) {
            404 -> "GitHub 仓库还没有已发布的正式 Release（404）。请确认仓库地址正确，并在 Releases 中发布非 Draft、非 Pre-release 且带 APK 附件的版本。$suffix"
            403, 429 -> "GitHub 接口访问受限（HTTP $code，可能触发匿名访问限流），请稍后再试。$suffix"
            in 500..599 -> "GitHub 服务暂时异常（HTTP $code），请稍后再试。$suffix"
            else -> "GitHub 请求失败（HTTP $code）。$suffix"
        }
    }
}
