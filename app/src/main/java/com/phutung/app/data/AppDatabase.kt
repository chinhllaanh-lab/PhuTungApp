package com.phutung.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [BrandEntity::class, VehicleModelEntity::class, PartEntity::class, PartImageEntity::class],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun partDao(): PartDao

    companion object {
        @Volatile private var INSTANCE: AppDatabase? = null

        fun get(context: Context): AppDatabase =
            INSTANCE ?: synchronized(this) {
                Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "phutung.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE brands ADD COLUMN avatarPath TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE vehicle_models ADD COLUMN avatarPath TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE parts ADD COLUMN thumbnailPath TEXT NOT NULL DEFAULT ''")
            }
        }
    }
}