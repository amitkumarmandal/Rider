package com.rider.app.core.database

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "users")
data class UserEntity(
  @PrimaryKey val id: String,
  val payloadJson: String,
)

@Entity(tableName = "tours")
data class TourEntity(
  @PrimaryKey val id: String,
  val title: String,
  val status: String,
  val isDeleted: Boolean,
  val startDateIso: String,
  val updatedAtEpochMs: Long,
  val payloadJson: String,
)

@Entity(tableName = "polls")
data class PollEntity(
  @PrimaryKey val id: String,
  val createdAtEpochMs: Long,
  val payloadJson: String,
)

@Entity(tableName = "holidays")
data class HolidayEntity(
  @PrimaryKey val id: String,
  val regionCode: String,
  val dateIso: String,
  val payloadJson: String,
)

@Entity(tableName = "media_folders")
data class MediaFolderEntity(
  @PrimaryKey val id: String,
  val tourId: String,
  val createdAtEpochMs: Long,
  val payloadJson: String,
)

@Entity(tableName = "media_items")
data class MediaItemEntity(
  @PrimaryKey val id: String,
  val tourId: String,
  val folderId: String,
  val createdAtEpochMs: Long,
  val payloadJson: String,
)

@Entity(tableName = "storage_config")
data class StorageConfigEntity(
  @PrimaryKey val id: String = "singleton",
  val payloadJson: String,
)

/**
 * Local personal expense records linked to tour ledger transactions.
 * Cleaned up automatically when a tour is soft-deleted.
 */
@Entity(
  tableName = "personal_expenses",
  indices = [Index(value = ["tourId"]), Index(value = ["ledgerTransactionId"])],
)
data class PersonalExpenseEntity(
  @PrimaryKey val id: String,
  val tourId: String,
  val ledgerTransactionId: String,
  val title: String,
  val amountInr: Int,
  val category: String,
  val userId: String,
  val createdAtEpochMs: Long,
)

/**
 * Persistent local draft storage for the 5-step Tour Creation Wizard.
 */
@Entity(tableName = "tour_drafts")
data class TourDraftEntity(
  @PrimaryKey val id: String = "wizard_active_draft",
  val stepIndex: Int,
  val updatedAtEpochMs: Long,
  val payloadJson: String,
)

/**
 * Local sync outbox staging every Firestore-mapped document mutation so
 * moving to Firebase later only requires draining this queue.
 */
@Entity(
  tableName = "sync_outbox",
  indices = [Index(value = ["collectionName"]), Index(value = ["syncState"])],
)
data class SyncOutboxEntity(
  @PrimaryKey val outboxKey: String, // "$collectionName:$documentId"
  val collectionName: String,
  val documentId: String,
  val operation: String, // "UPSERT" | "DELETE"
  val payloadJson: String,
  val syncState: String, // "LOCAL_ONLY" | "PENDING_FIREBASE" | "SYNCED"
  val updatedAtEpochMs: Long,
)

@Entity(
  tableName = "chat_messages",
  indices = [Index(value = ["roomId"])],
)
data class ChatMessageEntity(
  @PrimaryKey val id: String,
  val roomId: String,
  val createdAtEpochMs: Long,
  val payloadJson: String,
)

@Entity(tableName = "app_config_blobs")
data class AppConfigBlobEntity(
  @PrimaryKey val id: String,
  val payloadJson: String,
)
