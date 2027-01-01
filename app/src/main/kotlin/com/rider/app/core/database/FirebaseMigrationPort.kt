package com.rider.app.core.database

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream

object FirestoreCollections {
  const val USERS = "users"
  const val TOURS = "tours"
  const val POLLS = "polls"
  const val HOLIDAYS = "holidays"
  const val MEDIA_FOLDERS = "media_folders"
  const val MEDIA_ITEMS = "media_items"
  const val PERSONAL_EXPENSES = "personal_expenses"
  const val STORAGE_CONFIG = "storage_config"
  const val LOCATION_CONFIG = "location_config"
  const val AI_CONFIG = "ai_config"
  const val CHAT_MESSAGES = "chat_messages"
  const val APP_SETTINGS = "app_settings"
  const val CHAT_MODERATION = "chat_moderation"
}

enum class OutboxSyncState(val label: String) {
  LOCAL_ONLY("Local Only"),
  PENDING_FIREBASE("Queued for Firebase"),
  SYNCED("Synced"),
}

enum class OutboxOperation {
  UPSERT,
  DELETE,
}

data class LocalDbStats(
  val usersCount: Int = 0,
  val toursCount: Int = 0,
  val pollsCount: Int = 0,
  val holidaysCount: Int = 0,
  val mediaFoldersCount: Int = 0,
  val mediaItemsCount: Int = 0,
  val personalExpensesCount: Int = 0,
  val draftCount: Int = 0,
  val pendingOutboxCount: Int = 0,
  val totalOutboxCount: Int = 0,
)

/**
 * Contract for migrating local Room collections to Firebase Firestore/RTDB later.
 * Swap [LocalOnlyFirebaseSyncPort] with a Firestore implementation once Firebase is configured.
 */
interface FirebaseSyncPort {
  val isFirebaseConnected: Boolean
  suspend fun pushDocument(collection: String, documentId: String, payloadJson: String): Result<Unit>
  suspend fun deleteDocument(collection: String, documentId: String): Result<Unit>
  suspend fun backfillAll(pendingItems: List<SyncOutboxEntity>): Result<Int>
}

class LocalOnlyFirebaseSyncPort : FirebaseSyncPort {
  override val isFirebaseConnected: Boolean = false

  override suspend fun pushDocument(collection: String, documentId: String, payloadJson: String): Result<Unit> {
    return Result.failure(IllegalStateException("Firebase not connected yet. Staged $collection/$documentId in local sync_outbox."))
  }

  override suspend fun deleteDocument(collection: String, documentId: String): Result<Unit> {
    return Result.failure(IllegalStateException("Firebase not connected yet. Staged delete for $collection/$documentId."))
  }

  override suspend fun backfillAll(pendingItems: List<SyncOutboxEntity>): Result<Int> {
    return Result.failure(IllegalStateException("Firebase SDK not configured yet (${pendingItems.size} items ready in local outbox)."))
  }
}

@Serializable
data class FirestoreExportSnapshot(
  val schemaVersion: Int = 2,
  val exportedAtEpochMs: Long,
  val collections: Map<String, Map<String, String>>,
)

object LocalDbMigrationHelper {
  private val prettyJson = Json { prettyPrint = true; encodeDefaults = true }

  fun outboxKey(collection: String, documentId: String): String = "$collection:$documentId"

  fun createOutboxEntry(
    collection: String,
    documentId: String,
    operation: OutboxOperation,
    payloadJson: String,
    nowEpochMs: Long = System.currentTimeMillis(),
  ): SyncOutboxEntity = SyncOutboxEntity(
    outboxKey = outboxKey(collection, documentId),
    collectionName = collection,
    documentId = documentId,
    operation = operation.name,
    payloadJson = payloadJson,
    syncState = OutboxSyncState.PENDING_FIREBASE.name,
    updatedAtEpochMs = nowEpochMs,
  )

  suspend fun buildFirestoreSnapshot(dao: RiderDao): FirestoreExportSnapshot {
    val usersMap = dao.getAllUsersOnce().associate { it.id to it.payloadJson }
    val toursMap = dao.getAllToursOnce().associate { it.id to it.payloadJson }
    val pollsMap = dao.getAllPollsOnce().associate { it.id to it.payloadJson }
    val holidaysMap = dao.getAllHolidaysOnce().associate { it.id to it.payloadJson }
    val foldersMap = dao.getAllMediaFoldersOnce().associate { it.id to it.payloadJson }
    val mediaMap = dao.getAllMediaItemsOnce().associate { it.id to it.payloadJson }
    val storageMap = dao.getStorageConfigOnce()?.let { mapOf(it.id to it.payloadJson) } ?: emptyMap()

    return FirestoreExportSnapshot(
      exportedAtEpochMs = System.currentTimeMillis(),
      collections = mapOf(
        FirestoreCollections.USERS to usersMap,
        FirestoreCollections.TOURS to toursMap,
        FirestoreCollections.POLLS to pollsMap,
        FirestoreCollections.HOLIDAYS to holidaysMap,
        FirestoreCollections.MEDIA_FOLDERS to foldersMap,
        FirestoreCollections.MEDIA_ITEMS to mediaMap,
        FirestoreCollections.STORAGE_CONFIG to storageMap,
      ),
    )
  }

  suspend fun exportSnapshotFile(context: Context, dao: RiderDao): File {
    val snapshot = buildFirestoreSnapshot(dao)
    val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
    val file = File(exportDir, "Rider_LocalDB_FirestoreExport.json")
    FileOutputStream(file).use { fos ->
      fos.write(prettyJson.encodeToString(snapshot).toByteArray(Charsets.UTF_8))
    }
    return file
  }

  fun shareExportedJson(context: Context, file: File) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent = Intent(Intent.ACTION_SEND).apply {
      type = "application/json"
      putExtra(Intent.EXTRA_STREAM, uri)
      putExtra(Intent.EXTRA_SUBJECT, "Rider Local Database Snapshot (Firestore-Ready)")
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Export Local Database JSON"))
  }
}
