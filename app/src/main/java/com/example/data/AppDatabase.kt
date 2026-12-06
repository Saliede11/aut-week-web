package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        PersonalEventEntity::class,
        EventNoteEntity::class,
        ImportedPlaceEntity::class,
        BookEntity::class,
        LmsItemEntity::class,
        LmsCourseEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun personalEventDao(): PersonalEventDao
    abstract fun eventNoteDao(): EventNoteDao
    abstract fun importedPlaceDao(): ImportedPlaceDao
    abstract fun bookDao(): BookDao
    abstract fun lmsDao(): LmsDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "aut_week.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
