package com.rider.app.core.database

import androidx.room.Entity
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
