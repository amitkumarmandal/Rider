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

  @Query("SELECT COUNT(*) FROM users")
  suspend fun countUsers(): Int

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertUsers(items: List<UserEntity>)

  @Query("SELECT * FROM tours WHERE isDeleted = 0 ORDER BY startDateIso ASC")
  fun observeActiveTours(): Flow<List<TourEntity>>

  @Query("SELECT * FROM tours ORDER BY updatedAtEpochMs DESC")
  fun observeAllToursIncludingDeleted(): Flow<List<TourEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertTours(items: List<TourEntity>)

  @Query("SELECT * FROM polls ORDER BY createdAtEpochMs DESC")
  fun observePolls(): Flow<List<PollEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertPolls(items: List<PollEntity>)

  @Query("SELECT * FROM holidays ORDER BY dateIso ASC")
  fun observeHolidays(): Flow<List<HolidayEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertHolidays(items: List<HolidayEntity>)

  @Query("SELECT * FROM media_folders ORDER BY createdAtEpochMs DESC")
  fun observeMediaFolders(): Flow<List<MediaFolderEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertMediaFolders(items: List<MediaFolderEntity>)

  @Query("SELECT * FROM media_items ORDER BY createdAtEpochMs DESC")
  fun observeMediaItems(): Flow<List<MediaItemEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertMediaItems(items: List<MediaItemEntity>)

  @Query("SELECT * FROM storage_config WHERE id = 'singleton' LIMIT 1")
  fun observeStorageConfig(): Flow<StorageConfigEntity?>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertStorageConfig(config: StorageConfigEntity)
}
