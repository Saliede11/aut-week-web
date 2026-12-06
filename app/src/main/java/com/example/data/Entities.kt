package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "personal_events")
data class PersonalEventEntity(
    @PrimaryKey val id: Long,
    val kind: String,
    val title: String,
    val day: Int,
    val start: Int,
    val end: Int
)

@Entity(tableName = "event_notes")
data class EventNoteEntity(
    @PrimaryKey val eventKey: String,
    val text: String?,
    val remindAt: Long?,
    val remindId: Int?
)

@Entity(tableName = "imported_places")
data class ImportedPlaceEntity(
    @PrimaryKey val id: String,
    val type: String,
    val name: String,
    val weeksJson: String
)

@Entity(tableName = "books")
data class BookEntity(
    @PrimaryKey val id: String,
    val title: String,
    val barcode: String,
    val loc: String,
    val loan: String,
    val days: Int?,
    val due: String,
    val late: String,
    val resv: Int,
    val rc: Int?,
    val manualRenewCount: Int
)

@Entity(tableName = "lms_items")
data class LmsItemEntity(
    @PrimaryKey val id: String,
    val kind: String,
    val title: String,
    val course: String,
    val start: Long,
    val end: Long,
    val point: Boolean,
    val only: String,
    val todo: Boolean?,
    val actionName: String
)

@Entity(tableName = "lms_courses")
data class LmsCourseEntity(
    @PrimaryKey val keyId: String,
    val courseId: String,
    val name: String
)
