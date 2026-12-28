package com.rider.app.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
  entities = [
    UserEntity::class,
    TourEntity::class,
    PollEntity::class,
    HolidayEntity::class,
    MediaFolderEntity::class,
    MediaItemEntity::class,
    StorageConfigEntity::class,
  ],
  version = 1,
  exportSchema = false,
)
abstract class RiderDatabase : RoomDatabase() {
  abstract fun riderDao(): RiderDao

  companion object {
    @Volatile private var INSTANCE: RiderDatabase? = null

    fun getInstance(context: Context): RiderDatabase {
      return INSTANCE ?: synchronized(this) {
        INSTANCE ?: Room.databaseBuilder(
          context.applicationContext,
          RiderDatabase::class.java,
          "rider_app.db",
        ).build().also { INSTANCE = it }
      }
    }
  }
}
