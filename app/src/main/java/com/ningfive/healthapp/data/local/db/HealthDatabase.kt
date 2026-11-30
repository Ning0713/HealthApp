package com.ningfive.healthapp.data.local.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.ningfive.healthapp.data.local.dao.BackupDao
import com.ningfive.healthapp.data.local.dao.BodyRecordDao
import com.ningfive.healthapp.data.local.dao.ExerciseDao
import com.ningfive.healthapp.data.local.dao.FastingDao
import com.ningfive.healthapp.data.local.dao.FoodDao
import com.ningfive.healthapp.data.local.dao.WaterDao
import com.ningfive.healthapp.data.local.entity.BodyRecordEntity
import com.ningfive.healthapp.data.local.entity.ExerciseItemEntity
import com.ningfive.healthapp.data.local.entity.ExerciseLogEntity
import com.ningfive.healthapp.data.local.entity.FastingSessionEntity
import com.ningfive.healthapp.data.local.entity.FoodItemEntity
import com.ningfive.healthapp.data.local.entity.FoodLogEntity
import com.ningfive.healthapp.data.local.entity.WaterLogEntity

@Database(
    entities = [
        FoodItemEntity::class,
        FoodLogEntity::class,
        ExerciseItemEntity::class,
        ExerciseLogEntity::class,
        WaterLogEntity::class,
        BodyRecordEntity::class,
        FastingSessionEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class HealthDatabase : RoomDatabase() {
    abstract fun foodDao(): FoodDao
    abstract fun exerciseDao(): ExerciseDao
    abstract fun waterDao(): WaterDao
    abstract fun bodyRecordDao(): BodyRecordDao
    abstract fun fastingDao(): FastingDao
    abstract fun backupDao(): BackupDao

    companion object {
        private const val DB_NAME = "health_app_v1.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE food_items ADD COLUMN brand TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE food_items ADD COLUMN aliases TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE food_items ADD COLUMN ingredientsNote TEXT NOT NULL DEFAULT ''")
            }
        }

        fun create(context: Context): HealthDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                HealthDatabase::class.java,
                DB_NAME
            )
                .addMigrations(MIGRATION_1_2)
                .build()
    }
}
