package com.qingzhang.ledger.update

enum class UpdatePhase {
    IDLE,
    CHECKING,
    UP_TO_DATE,
    NEW_VERSION,
    DOWNLOADING,
    READY_TO_INSTALL,
    INSTALLING_LAUNCHED,
    ERROR,
}

data class RemoteRelease(
    val tagName: String,
    val versionName: String,
    val notes: String,
    val publishedAt: String,
    val pageUrl: String,
    val assetName: String,
    val assetUrl: String,
    val assetSize: Long,
    val digestSha256: String?,
)

data class DownloadedPackage(
    val filePath: String,
    val versionCode: Long,
    val versionName: String,
    val sizeBytes: Long,
    val sha256: String,
)

data class UpdateState(
    val phase: UpdatePhase = UpdatePhase.IDLE,
    val currentVersionName: String = "",
    val currentVersionCode: Long = 0L,
    val remote: RemoteRelease? = null,
    val progress: Float = 0f,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val downloaded: DownloadedPackage? = null,
    val message: String = "",
)

data class UpdateBackupItem(
    val fileName: String,
    val filePath: String,
    val createdAtMillis: Long,
    val sizeBytes: Long,
    val txnCount: Int,
    val trashCount: Int,
    val giftCount: Int,
    val sha256: String,
)

data class UpdateCompletionInfo(
    val targetVersionCode: Long,
    val targetVersionName: String,
    val backupFileName: String,
    val backupExists: Boolean,
    val loadFailed: Boolean,
)

class UpdateException(message: String) : Exception(message)
