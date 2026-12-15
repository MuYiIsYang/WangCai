package com.ai.wangcai.data

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * 数据库迁移仓库
 * 统一管理所有手动迁移逻辑 (Manual Migrations)
 * 
 * 注意：从版本 22 (UUID 分布式架构) 开始，旧的数字 ID 迁移逻辑已被移除。
 * 后续的版本演进请在此处添加新的 MIGRATION 对象。
 */
object DatabaseMigrations {

    val MIGRATION_22_23 = object : Migration(22, 23) {
        override fun migrate(db: SupportSQLiteDatabase) {
            // 防御性处理：检查列是否已经存在，避免重复添加导致闪退
            val cursor = db.query("PRAGMA table_info(consumption_logs)")
            var exists = false
            while (cursor.moveToNext()) {
                val nameIndex = cursor.getColumnIndex("name")
                if (nameIndex != -1 && cursor.getString(nameIndex) == "grossWeight") {
                    exists = true
                    break
                }
            }
            cursor.close()
            
            if (!exists) {
                db.execSQL("ALTER TABLE consumption_logs ADD COLUMN grossWeight REAL NOT NULL DEFAULT 0")
            }
        }
    }

    val MIGRATION_23_24 = object : Migration(23, 24) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("""
                CREATE TABLE IF NOT EXISTS `deworming_logs` (
                    `id` TEXT NOT NULL,
                    `timestamp` INTEGER NOT NULL,
                    `recordTime` TEXT NOT NULL,
                    `type` TEXT NOT NULL,
                    `isSynced` INTEGER NOT NULL,
                    PRIMARY KEY(`id`)
                )
            """.trimIndent())
        }
    }

    val MIGRATION_24_25 = object : Migration(24, 25) {
        override fun migrate(db: SupportSQLiteDatabase) {
            val cursor = db.query("PRAGMA table_info(consumption_logs)")
            var exists = false
            while (cursor.moveToNext()) {
                val nameIndex = cursor.getColumnIndex("name")
                if (nameIndex != -1 && cursor.getString(nameIndex) == "changeDetail") {
                    exists = true
                    break
                }
            }
            cursor.close()
            
            if (!exists) {
                db.execSQL("ALTER TABLE consumption_logs ADD COLUMN changeDetail TEXT")
            }

            try {
                db.execSQL("UPDATE consumption_logs SET timestamp = (strftime('%s', replace(substr(recordTime, 1, 19), 'T', ' ')) * 1000) WHERE timestamp = 0 AND recordTime IS NOT NULL AND recordTime != ''")
            } catch (_: Exception) {}
        }
    }

    val MIGRATION_25_26 = object : Migration(25, 26) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("UPDATE medications SET name = REPLACE(name, '牛磺胺', '牛磺酸') WHERE name LIKE '%牛磺胺%'")
            db.execSQL("UPDATE medication_logs SET medicationName = REPLACE(medicationName, '牛磺胺', '牛磺酸') WHERE medicationName LIKE '%牛磺胺%'")
            db.execSQL("UPDATE snacks SET name = REPLACE(name, '牛磺胺', '牛磺酸') WHERE name LIKE '%牛磺胺%'")
            db.execSQL("UPDATE snack_logs SET snackName = REPLACE(snackName, '牛磺胺', '牛磺酸') WHERE snackName LIKE '%牛磺胺%'")
            db.execSQL("UPDATE activity_logs SET details = REPLACE(details, '牛磺胺', '牛磺酸') WHERE details LIKE '%牛磺胺%'")
        }
    }

    // 所有的手动迁移逻辑汇总
    fun all(): Array<Migration> = arrayOf(
        MIGRATION_22_23,
        MIGRATION_23_24,
        MIGRATION_24_25,
        MIGRATION_25_26
    )
}
