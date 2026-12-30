package com.cxanswer.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.cxanswer.CxApplication

@Database(entities = [AnswerCacheEntity::class], version = 2, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun answerDao(): AnswerDao

    companion object {
        private val upgrade = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE answer_cache ADD COLUMN confirmed INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE answer_cache ADD COLUMN origin TEXT NOT NULL DEFAULT '旧缓存'")
            }
        }

        fun get(context: Context): AppDatabase = (context.applicationContext as CxApplication).database

        internal fun open(app: CxApplication): AppDatabase =
            Room.databaseBuilder(app, AppDatabase::class.java, "cx_answer.db").addMigrations(upgrade).build()
    }
}
