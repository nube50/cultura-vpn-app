package io.nekohasekai.sfa.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [Profile::class, RemoteServer::class, VlessProvider::class],
    version = 4,
    exportSchema = true,
)
abstract class ProfileDatabase : RoomDatabase() {
    abstract fun profileDao(): Profile.Dao

    abstract fun remoteServerDao(): RemoteServer.Dao

    abstract fun vlessProviderDao(): VlessProvider.Dao

    companion object {
        val MIGRATION_1_2 =
            object : Migration(1, 2) {
                override fun migrate(database: SupportSQLiteDatabase) {
                    // Add icon column to profiles table with default value null
                    database.execSQL("ALTER TABLE profiles ADD COLUMN icon TEXT DEFAULT NULL")
                }
            }

        val MIGRATION_2_3 =
            object : Migration(2, 3) {
                override fun migrate(database: SupportSQLiteDatabase) {
                    database.execSQL(
                        "CREATE TABLE IF NOT EXISTS `remote_servers` (" +
                            "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                            "`userOrder` INTEGER NOT NULL, " +
                            "`name` TEXT NOT NULL, " +
                            "`url` TEXT NOT NULL, " +
                            "`secret` TEXT NOT NULL)",
                    )
                }
            }

        val MIGRATION_3_4 =
            object : Migration(3, 4) {
                override fun migrate(database: SupportSQLiteDatabase) {
                    database.execSQL(
                        "CREATE TABLE IF NOT EXISTS `vless_providers` (" +
                            "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                            "`user_order` INTEGER NOT NULL DEFAULT 0, " +
                            "`name` TEXT NOT NULL, " +
                            "`tag` TEXT NOT NULL DEFAULT '', " +
                            "`server` TEXT NOT NULL, " +
                            "`server_port` INTEGER NOT NULL DEFAULT 443, " +
                            "`uuid` TEXT NOT NULL, " +
                            "`sni` TEXT NOT NULL DEFAULT '', " +
                            "`insecure` INTEGER NOT NULL DEFAULT 1, " +
                            "`fingerprint` TEXT NOT NULL DEFAULT 'chrome', " +
                            "`transport_type` TEXT NOT NULL DEFAULT 'ws', " +
                            "`transport_path` TEXT NOT NULL DEFAULT '/', " +
                            "`transport_host` TEXT NOT NULL DEFAULT '', " +
                            "`flow` TEXT NOT NULL DEFAULT '', " +
                            "`security` TEXT NOT NULL DEFAULT 'reality', " +
                            "`is_active` INTEGER NOT NULL DEFAULT 1)",
                    )
                }
            }
    }
}
