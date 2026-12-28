package com.rider.app.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
  entities = [
    UserEntity::class,
    TourEntity::class,
    PollEntity::class,
    HolidayEntity::class,
    MediaFolderEntity::class,
    MediaItemEntity::class,
    StorageConfigEntity::class,
    PersonalExpenseEntity::class,
    TourDraftEntity::class,
    SyncOutboxEntity::class,
  ],
  version = 2,
  exportSchema = false,
)
abstract class RiderDatabase : RoomDatabase() {
  abstract fun riderDao(): RiderDao

  companion object {
    @Volatile private var INSTANCE: RiderDatabase? = null

    val MIGRATION_1_2: Migration = object : Migration(1, 2) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS `personal_expenses` (
            `id` TEXT NOT NULL,
            `tourId` TEXT NOT NULL,
            `ledgerTransactionId` TEXT NOT NULL,
            `title` TEXT NOT NULL,
            `amountInr` INTEGER NOT NULL,
            `category` TEXT NOT NULL,
            `userId` TEXT NOT NULL,
            `createdAtEpochMs` INTEGER NOT NULL,
            PRIMARY KEY(`id`)
          )
          """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_personal_expenses_tourId` ON `personal_expenses` (`tourId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_personal_expenses_ledgerTransactionId` ON `personal_expenses` (`ledgerTransactionId`)")

        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS `tour_drafts` (
            `id` TEXT NOT NULL,
            `stepIndex` INTEGER NOT NULL,
            `updatedAtEpochMs` INTEGER NOT NULL,
            `payloadJson` TEXT NOT NULL,
            PRIMARY KEY(`id`)
          )
          """.trimIndent()
        )

        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS `sync_outbox` (
            `outboxKey` TEXT NOT NULL,
            `collectionName` TEXT NOT NULL,
            `documentId` TEXT NOT NULL,
            `operation` TEXT NOT NULL,
            `payloadJson` TEXT NOT NULL,
            `syncState` TEXT NOT NULL,
            `updatedAtEpochMs` INTEGER NOT NULL,
            PRIMARY KEY(`outboxKey`)
          )
          """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_sync_outbox_collectionName` ON `sync_outbox` (`collectionName`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_sync_outbox_syncState` ON `sync_outbox` (`syncState`)")
      }
    }

    fun getInstance(context: Context): RiderDatabase {
      return INSTANCE ?: synchronized(this) {
        INSTANCE ?: Room.databaseBuilder(
          context.applicationContext,
          RiderDatabase::class.java,
          "rider_app.db",
        )
          .addMigrations(MIGRATION_1_2)
          .build()
          .also { INSTANCE = it }
      }
    }
  }
}
