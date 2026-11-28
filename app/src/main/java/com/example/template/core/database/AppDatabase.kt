package com.example.template.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.template.core.database.dao.RouterRuleDao
import com.example.template.core.database.dao.WebhookLogDao
import com.example.template.core.database.entity.RouterRuleEntity
import com.example.template.core.database.entity.WebhookLogEntity

/**
 * AppDatabase: the Room database (one SQLite file: "app.db").
 *
 * Legacy mapping: replaces your SQLiteOpenHelper subclass. Room generates `AppDatabase_Impl` at
 * build time via KSP; queries are verified against the schema at *compile time*.
 *
 * Adding a table: add the entity to `entities`, bump `version`, add a Migration (or rely on the
 * destructive fallback during early development). Schemas are exported to app/schemas/.
 */
@Database(
    entities = [WebhookLogEntity::class, RouterRuleEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun webhookLogDao(): WebhookLogDao
    abstract fun routerRuleDao(): RouterRuleDao

    companion object {
        private const val DB_NAME = "app.db"

        // @Volatile makes writes visible across threads immediately (classic double-checked locking).
        @Volatile
        private var instance: AppDatabase? = null

        /** Process-wide singleton. Prefer creating it once in Application and passing it down. */
        fun getInstance(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, DB_NAME)
                    // DEV ONLY: wipes data when the version changes without a Migration.
                    // Replace with .addMigrations(MIGRATION_1_2, ...) before shipping real user data.
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { instance = it }
            }
    }
}
