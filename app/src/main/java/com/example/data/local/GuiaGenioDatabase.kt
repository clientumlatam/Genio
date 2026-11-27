package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
  entities = [
    PublishedBusinessEntity::class,
    FavoriteBusinessEntity::class,
    FavoriteColorEntity::class,
    ImportedPlaceEntity::class,
    OsmCacheEntity::class,
  ],
  version = 6,
  exportSchema = false,
)
abstract class GuiaGenioDatabase : RoomDatabase() {
  abstract fun businessDao(): BusinessDao

  companion object {
    @Volatile private var INSTANCE: GuiaGenioDatabase? = null

    internal val MIGRATION_1_2 =
      object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `osm_search_cache` (
              `cacheKey` TEXT NOT NULL,
              `payloadJson` TEXT NOT NULL,
              `cachedAtMillis` INTEGER NOT NULL,
              PRIMARY KEY(`cacheKey`)
            )
            """.trimIndent()
          )
        }
      }

    internal val MIGRATION_2_3 =
      object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            "ALTER TABLE `published_businesses` ADD COLUMN `ownerUserId` TEXT NOT NULL DEFAULT ''"
          )
          db.execSQL(
            "ALTER TABLE `published_businesses` ADD COLUMN `firestoreDocId` TEXT NOT NULL DEFAULT ''"
          )
          db.execSQL(
            "ALTER TABLE `published_businesses` ADD COLUMN `createdAtMillis` INTEGER NOT NULL DEFAULT 0"
          )
        }
      }

    internal val MIGRATION_3_4 =
      object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            "ALTER TABLE `published_businesses` ADD COLUMN `status` TEXT NOT NULL DEFAULT 'PENDING'"
          )
          db.execSQL(
            "ALTER TABLE `favorite_businesses` ADD COLUMN `status` TEXT NOT NULL DEFAULT 'APPROVED'"
          )
        }
      }

    internal val MIGRATION_4_5 =
      object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `favorite_colors` (
              `colorId` TEXT NOT NULL,
              `code` TEXT NOT NULL,
              `name` TEXT NOT NULL,
              `hex` TEXT NOT NULL,
              `colorArgb` INTEGER NOT NULL,
              `category` TEXT NOT NULL,
              `savedAt` INTEGER NOT NULL,
              PRIMARY KEY(`colorId`)
            )
            """.trimIndent()
          )
        }
      }

    internal val MIGRATION_5_6 =
      object : Migration(5, 6) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `imported_places` (
              `placeId` TEXT NOT NULL,
              `name` TEXT NOT NULL,
              `categoryId` TEXT NOT NULL,
              `categoryName` TEXT NOT NULL,
              `localityId` TEXT NOT NULL,
              `localityName` TEXT NOT NULL,
              `address` TEXT NOT NULL,
              `latitude` REAL NOT NULL,
              `longitude` REAL NOT NULL,
              `phoneNumber` TEXT,
              `whatsappNumber` TEXT,
              `websiteUri` TEXT,
              `description` TEXT,
              `isOpenNow` INTEGER,
              `openingHoursRaw` TEXT,
              `hasDelivery` INTEGER NOT NULL,
              `source` TEXT NOT NULL,
              `markerColorArgb` INTEGER NOT NULL,
              `syncedAtMillis` INTEGER NOT NULL,
              PRIMARY KEY(`placeId`)
            )
            """.trimIndent()
          )
        }
      }

    fun getInstance(context: Context): GuiaGenioDatabase {
      return INSTANCE
        ?: synchronized(this) {
          INSTANCE
            ?: Room.databaseBuilder(
                context.applicationContext,
                GuiaGenioDatabase::class.java,
                "guia_genio.db",
              )
              .addMigrations(
                MIGRATION_1_2,
                MIGRATION_2_3,
                MIGRATION_3_4,
                MIGRATION_4_5,
                MIGRATION_5_6,
              )
              .fallbackToDestructiveMigration(dropAllTables = true)
              .build()
              .also { INSTANCE = it }
        }
    }
  }
}
