package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface PersonalEventDao {
    @Query("SELECT * FROM personal_events ORDER BY day ASC, start ASC")
    fun observeAll(): Flow<List<PersonalEventEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: PersonalEventEntity)

    @Query("DELETE FROM personal_events WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM personal_events")
    suspend fun clearAll()
}

@Dao
interface EventNoteDao {
    @Query("SELECT * FROM event_notes")
    fun observeAll(): Flow<List<EventNoteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: EventNoteEntity)

    @Query("DELETE FROM event_notes WHERE eventKey = :key")
    suspend fun deleteByKey(key: String)
}

@Dao
interface ImportedPlaceDao {
    @Query("SELECT * FROM imported_places")
    fun observeAll(): Flow<List<ImportedPlaceEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<ImportedPlaceEntity>)

    @Query("DELETE FROM imported_places")
    suspend fun clearAll()

    @Transaction
    suspend fun replaceAll(items: List<ImportedPlaceEntity>) {
        clearAll()
        if (items.isNotEmpty()) insertAll(items)
    }
}

@Dao
interface BookDao {
    @Query("SELECT * FROM books")
    fun observeAll(): Flow<List<BookEntity>>

    @Query("SELECT * FROM books")
    suspend fun getAllOnce(): List<BookEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<BookEntity>)

    @Query("UPDATE books SET manualRenewCount = :count WHERE id = :id")
    suspend fun updateManualRenew(id: String, count: Int)

    @Query("DELETE FROM books")
    suspend fun clearAll()

    @Transaction
    suspend fun replaceAll(items: List<BookEntity>) {
        clearAll()
        if (items.isNotEmpty()) insertAll(items)
    }
}

@Dao
interface LmsDao {
    @Query("SELECT * FROM lms_items ORDER BY start ASC")
    fun observeItems(): Flow<List<LmsItemEntity>>

    @Query("SELECT * FROM lms_courses")
    fun observeCourses(): Flow<List<LmsCourseEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItems(items: List<LmsItemEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCourses(courses: List<LmsCourseEntity>)

    @Query("DELETE FROM lms_items")
    suspend fun clearItems()

    @Query("DELETE FROM lms_courses")
    suspend fun clearCourses()

    @Transaction
    suspend fun replaceAll(items: List<LmsItemEntity>, courses: List<LmsCourseEntity>) {
        clearItems()
        clearCourses()
        if (items.isNotEmpty()) insertItems(items)
        if (courses.isNotEmpty()) insertCourses(courses)
    }
}
