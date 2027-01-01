package com.rider.app.core.database

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Dao
interface AppMainDao {
  @Query("SELECT * FROM users")
  fun observeUsers(): Flow<List<UserEntity>>

  @Query("SELECT * FROM users")
  suspend fun getAllUsersOnce(): List<UserEntity>

  @Query("SELECT COUNT(*) FROM users")
  suspend fun countUsers(): Int

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertUsers(items: List<UserEntity>)

  @Query("DELETE FROM users WHERE id = :id")
  suspend fun deleteUserById(id: String)

  @Query("DELETE FROM users")
  suspend fun deleteAllUsers()

  @Query("SELECT * FROM app_config_blobs WHERE id = :id LIMIT 1")
  fun observeBlob(id: String): Flow<AppConfigBlobEntity?>

  @Query("SELECT * FROM app_config_blobs WHERE id = :id LIMIT 1")
  suspend fun getBlobOnce(id: String): AppConfigBlobEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertBlob(blob: AppConfigBlobEntity)
}

/**
 * Main Application Database (`rider_app_main.db`).
 * Stores application login users, Rider Group metadata, and per-group Firebase DB mappings.
 */
@Database(
  entities = [
    UserEntity::class,
    AppConfigBlobEntity::class,
  ],
  version = 1,
  exportSchema = false,
)
abstract class AppMainDatabase : RoomDatabase() {
  abstract fun mainDao(): AppMainDao

  companion object {
    @Volatile private var INSTANCE: AppMainDatabase? = null

    fun getInstance(context: Context): AppMainDatabase {
      return INSTANCE ?: synchronized(this) {
        INSTANCE ?: Room.databaseBuilder(
          context.applicationContext,
          AppMainDatabase::class.java,
          "rider_app_main.db",
        ).build().also { INSTANCE = it }
      }
    }
  }
}

/**
 * Manages separate Room SQLite databases per Rider Group (`rider_group_<groupId>.db`),
 * mirroring the per-group isolated Firebase database architecture.
 */
object GroupDatabaseManager {
  private val cache = mutableMapOf<String, RiderDatabase>()

  @Synchronized
  fun getDatabase(context: Context, groupId: String): RiderDatabase {
    val safeId = groupId.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "default" }
    return cache.getOrPut(safeId) {
      Room.databaseBuilder(
        context.applicationContext,
        RiderDatabase::class.java,
        "rider_group_${safeId}.db",
      )
        .addMigrations(RiderDatabase.MIGRATION_1_2, RiderDatabase.MIGRATION_2_3)
        .build()
    }
  }

  fun dbFileName(groupId: String): String {
    val safeId = groupId.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "default" }
    return "rider_group_${safeId}.db"
  }
}
