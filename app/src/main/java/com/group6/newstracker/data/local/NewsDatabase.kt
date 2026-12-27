package com.group6.newstracker.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ArticleEntity::class,
        FeedItemEntity::class,
        BookmarkEntity::class,
        ReadMarkEntity::class,
        FeedStateEntity::class,
    ],
    version = 2,
)
abstract class NewsDatabase : RoomDatabase() {
    abstract fun newsDao(): NewsDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE bookmarks ADD COLUMN note TEXT NOT NULL DEFAULT ''")
            }
        }

        fun create(context: Context): NewsDatabase =
            Room.databaseBuilder(context, NewsDatabase::class.java, "news.db")
                .addMigrations(MIGRATION_1_2)
                .build()
    }
}
