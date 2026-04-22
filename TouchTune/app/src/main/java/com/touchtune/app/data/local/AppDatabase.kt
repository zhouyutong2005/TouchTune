package com.touchtune.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.touchtune.app.data.local.dao.AudioFileDao
import com.touchtune.app.data.local.dao.AuthRecordDao
import com.touchtune.app.data.local.dao.UserDao
import com.touchtune.app.data.local.dao.VoiceprintDao
import com.touchtune.app.data.local.entity.AudioFileEntity
import com.touchtune.app.data.local.entity.AuthRecordEntity
import com.touchtune.app.data.local.entity.UserEntity
import com.touchtune.app.data.local.entity.VoiceprintTemplateEntity

@Database(
    entities = [
        UserEntity::class,
        VoiceprintTemplateEntity::class,
        AudioFileEntity::class,
        AuthRecordEntity::class
    ],
    version = 2,          // 版本从 1 升到 2（新增 mfcc_json 列）
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun voiceprintDao(): VoiceprintDao
    abstract fun audioFileDao(): AudioFileDao
    abstract fun authRecordDao(): AuthRecordDao

    companion object {
        /** 版本 1 → 2：auth_records 表新增 mfcc_json 列 */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE auth_records ADD COLUMN mfcc_json TEXT"
                )
            }
        }
    }
}
