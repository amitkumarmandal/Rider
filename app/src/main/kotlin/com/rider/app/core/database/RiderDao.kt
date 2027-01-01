package com.rider.app.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface RiderDao {
  @Query("SELECT * FROM users")
  fun observeUsers(): Flow<List<UserEntity>>

  @Query("SELECT * FROM users")
  suspend fun getAllUsersOnce(): List<UserEntity>

  @Query("SELECT COUNT(*) FROM users")
  suspend fun countUsers(): Int

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertUsers(items: List<UserEntity>)

  @Query("SELECT * FROM tours WHERE isDeleted = 0 ORDER BY startDateIso ASC")
  fun observeActiveTours(): Flow<List<TourEntity>>

  @Query("SELECT * FROM tours ORDER BY updatedAtEpochMs DESC")
  fun observeAllToursIncludingDeleted(): Flow<List<TourEntity>>

  @Query("SELECT * FROM tours")
  suspend fun getAllToursOnce(): List<TourEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertTours(items: List<TourEntity>)

  @Query("SELECT * FROM polls ORDER BY createdAtEpochMs DESC")
  fun observePolls(): Flow<List<PollEntity>>

  @Query("SELECT * FROM polls")
  suspend fun getAllPollsOnce(): List<PollEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertPolls(items: List<PollEntity>)

  @Query("SELECT * FROM holidays ORDER BY dateIso ASC")
  fun observeHolidays(): Flow<List<HolidayEntity>>

  @Query("SELECT * FROM holidays")
  suspend fun getAllHolidaysOnce(): List<HolidayEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertHolidays(items: List<HolidayEntity>)

  @Query("SELECT * FROM media_folders ORDER BY createdAtEpochMs DESC")
  fun observeMediaFolders(): Flow<List<MediaFolderEntity>>

  @Query("SELECT * FROM media_folders")
  suspend fun getAllMediaFoldersOnce(): List<MediaFolderEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertMediaFolders(items: List<MediaFolderEntity>)

  @Query("SELECT * FROM media_items ORDER BY createdAtEpochMs DESC")
  fun observeMediaItems(): Flow<List<MediaItemEntity>>

  @Query("SELECT * FROM media_items")
  suspend fun getAllMediaItemsOnce(): List<MediaItemEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertMediaItems(items: List<MediaItemEntity>)

  @Query("SELECT * FROM storage_config WHERE id = 'singleton' LIMIT 1")
  fun observeStorageConfig(): Flow<StorageConfigEntity?>

  @Query("SELECT * FROM storage_config WHERE id = 'singleton' LIMIT 1")
  suspend fun getStorageConfigOnce(): StorageConfigEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertStorageConfig(config: StorageConfigEntity)

  // Personal Expenses
  @Query("SELECT * FROM personal_expenses ORDER BY createdAtEpochMs DESC")
  fun observePersonalExpenses(): Flow<List<PersonalExpenseEntity>>

  @Query("SELECT * FROM personal_expenses WHERE tourId = :tourId")
  suspend fun getPersonalExpensesForTour(tourId: String): List<PersonalExpenseEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertPersonalExpense(item: PersonalExpenseEntity)

  @Query("DELETE FROM personal_expenses WHERE ledgerTransactionId = :txId")
  suspend fun deletePersonalExpenseByTxId(txId: String)

  @Query("DELETE FROM personal_expenses WHERE tourId = :tourId")
  suspend fun deletePersonalExpensesForTour(tourId: String)

  // Tour Wizard Drafts
  @Query("SELECT * FROM tour_drafts WHERE id = :draftId LIMIT 1")
  fun observeDraft(draftId: String = "wizard_active_draft"): Flow<TourDraftEntity?>

  @Query("SELECT * FROM tour_drafts WHERE id = :draftId LIMIT 1")
  suspend fun getDraftOnce(draftId: String = "wizard_active_draft"): TourDraftEntity?

  @Query("SELECT COUNT(*) FROM tour_drafts")
  fun observeDraftCount(): Flow<Int>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertDraft(draft: TourDraftEntity)

  @Query("DELETE FROM tour_drafts WHERE id = :draftId")
  suspend fun deleteDraft(draftId: String = "wizard_active_draft")

  // Firebase Sync Outbox
  @Query("SELECT * FROM sync_outbox ORDER BY updatedAtEpochMs DESC")
  fun observeSyncOutbox(): Flow<List<SyncOutboxEntity>>

  @Query("SELECT * FROM sync_outbox WHERE syncState != 'SYNCED' ORDER BY updatedAtEpochMs ASC")
  suspend fun getPendingOutboxOnce(): List<SyncOutboxEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertOutbox(items: List<SyncOutboxEntity>)

  // Club Chat & Moderation
  @Query("SELECT * FROM chat_messages ORDER BY createdAtEpochMs ASC")
  fun observeChatMessages(): Flow<List<ChatMessageEntity>>

  @Query("SELECT * FROM chat_messages")
  suspend fun getAllChatMessagesOnce(): List<ChatMessageEntity>

  @Query("SELECT COUNT(*) FROM chat_messages")
  suspend fun countChatMessages(): Int

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertChatMessages(items: List<ChatMessageEntity>)

  @Query("DELETE FROM chat_messages WHERE id = :id")
  suspend fun deleteChatMessageById(id: String)

  // App Config & Moderation Blobs
  @Query("SELECT * FROM app_config_blobs WHERE id = :id LIMIT 1")
  fun observeConfigBlob(id: String): Flow<AppConfigBlobEntity?>

  @Query("SELECT * FROM app_config_blobs WHERE id = :id LIMIT 1")
  suspend fun getConfigBlobOnce(id: String): AppConfigBlobEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertConfigBlob(blob: AppConfigBlobEntity)

  @Query("UPDATE sync_outbox SET syncState = :newState WHERE outboxKey IN (:keys)")
  suspend fun updateOutboxState(keys: List<String>, newState: String)

  @Query("DELETE FROM tours")
  suspend fun deleteAllTours()

  @Query("DELETE FROM polls")
  suspend fun deleteAllPolls()

  @Query("DELETE FROM chat_messages")
  suspend fun deleteAllChatMessages()

  @Query("DELETE FROM media_folders")
  suspend fun deleteAllMediaFolders()

  @Query("DELETE FROM media_items")
  suspend fun deleteAllMediaItems()

  @Query("DELETE FROM personal_expenses")
  suspend fun deleteAllPersonalExpenses()

  @Query("DELETE FROM sync_outbox")
  suspend fun deleteAllOutbox()
}
