package com.group6.newstracker.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ArticleEntity::class,
        FeedItemEntity::class,
        BookmarkEntity::class,
        ReadMarkEntity::class,
        FeedStateEntity::class,
    ],
    version = 1,
)
abstract class NewsDatabase : RoomDatabase() {
    abstract fun newsDao(): NewsDao

    companion object {
        fun create(context: Context): NewsDatabase =
            Room.databaseBuilder(context, NewsDatabase::class.java, "news.db").build()
    }
}
