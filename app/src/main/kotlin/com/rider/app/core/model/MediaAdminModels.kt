package com.rider.app.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class MediaStorageProviderType(val displayName: String, val supportsDirectFolders: Boolean) {
  FTP("FTP / FTPS Server", true),
  GOOGLE_DRIVE("Google Drive", true),
  WETRANSFER("WeTransfer (Bundle / Link)", false),
}

@Serializable
enum class MediaUploadStatus(val label: String) {
  QUEUED("Queued"),
  UPLOADING("Uploading"),
  SYNCED("Synced"),
  FAILED("Failed"),
}

@Serializable
data class MediaStorageConfig(
  val activeProvider: MediaStorageProviderType = MediaStorageProviderType.GOOGLE_DRIVE,
  val ftpHost: String = "",
  val ftpPort: Int = 21,
  val ftpUseTls: Boolean = true,
  val ftpUsername: String = "",
  val ftpBasePath: String = "/RiderMedia",
  val googleDriveRootFolderId: String = "",
  val googleDriveAccountEmail: String = "",
  val weTransferDefaultMessage: String = "Shared via Rider App",
  val lastConnectionCheckMessage: String = "Not tested yet",
  val lastConnectionSuccess: Boolean = false,
)

@Serializable
data class MediaFolder(
  val id: String,
  val tourId: String,
  val tourTitle: String,
  val memberId: String? = null,
  val memberName: String? = null,
  val remotePath: String,
  val providerType: MediaStorageProviderType,
  val createdByAdminId: String,
  val createdAtEpochMs: Long,
)

@Serializable
data class MediaItem(
  val id: String,
  val tourId: String,
  val tourTitle: String,
  val folderId: String,
  val memberId: String,
  val memberName: String,
  val fileName: String,
  val localUri: String = "",
  val remoteUrl: String = "",
  val locationLabel: String = "",
  val caption: String = "",
  val isVideo: Boolean = false,
  val sizeBytes: Long = 0L,
  val providerType: MediaStorageProviderType,
  val uploadStatus: MediaUploadStatus = MediaUploadStatus.SYNCED,
  val accentColorHex: Long = 0xFF1D4ED8,
  val createdAtEpochMs: Long,
)
