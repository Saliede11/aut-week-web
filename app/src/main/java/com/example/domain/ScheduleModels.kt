package com.example.domain

import kotlinx.serialization.Serializable
import java.time.LocalDate

enum class EventType(val key: String, val label: String) {
    FOOD("food", "غذا"),
    POOL("pool", "استخر"),
    GYM("gym", "باشگاه"),
    ME("me", "شخصی"),
    CLASS("class", "کلاس"),
    ASG("asg", "تمرین"),
    QUIZ("quiz", "کوئیز"),
    EXAM("exam", "امتحان"),
    BOOK("book", "کتاب");

    companion object {
        fun fromKey(key: String): EventType = entries.firstOrNull { it.key == key } ?: ME
    }
}

enum class ThemeMode(val key: String, val label: String) {
    SYSTEM("system", "سیستم"),
    LIGHT("light", "روشن"),
    DARK("dark", "تیره");

    companion object {
        fun fromKey(key: String): ThemeMode = entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}

enum class AppTab(val key: String, val label: String) {
    WEEK("week", "هفته"),
    DAY("day", "روز"),
    LMS("lms", "درس‌ها"),
    BOOKS("books", "کتاب‌ها"),
    CHAT("chat", "چت"),
    SETTINGS("settings", "تنظیمات")
}

@Serializable
data class PlaceDef(
    val id: String,
    val type: String,
    val name: String,
    val group: Int,
    val rest: Int
)

val PLACES = listOf(
    PlaceDef("28-14", "food", "پلی‌فود", 28, 14),
    PlaceDef("28-23", "food", "پلی‌فود بیرون‌بر", 28, 23),
    PlaceDef("28-1", "food", "سلف برادران دانشگاه", 28, 1),
    PlaceDef("28-2", "food", "کلین‌فود", 28, 2),
    PlaceDef("60-25", "pool", "استخر پسران", 60, 25),
    PlaceDef("62-27", "gym", "بدنسازی پسران", 62, 27),
    PlaceDef("28-18", "food", "سلف بیرون‌بر برادران", 28, 18),
    PlaceDef("28-19", "food", "سلف بیرون‌بر خواهران", 28, 19),
    PlaceDef("28-4", "food", "سلف خوابگاه ناصرالاسلامی", 28, 4),
    PlaceDef("28-5", "food", "سلف خواهران دانشگاه", 28, 5),
    PlaceDef("28-15", "food", "سلف خواهران دانشگاه دو", 28, 15),
    PlaceDef("28-22", "food", "سلف خواهران نفت", 28, 22),
    PlaceDef("28-3", "food", "سلف شام خوابگاه برادران", 28, 3),
    PlaceDef("28-9", "food", "سلف شام خوابگاه خواهران", 28, 9),
    PlaceDef("28-20", "food", "فروشگاه صبحانه دیلی‌مارکت", 28, 20)
)

val DEFAULT_PLACES = listOf("28-14", "28-23", "28-1", "28-2", "60-25", "62-27")

val DEFAULT_MEALS: Map<String, List<String>> = mapOf(
    "صبحانه" to listOf("07:30", "09:00"),
    "ناهار" to listOf("12:30", "14:00"),
    "شام" to listOf("18:30", "20:00"),
    "افطاری" to listOf("18:00", "19:00"),
    "سحری" to listOf("04:00", "05:00")
)

const val ONLINE_MAX_RENEW = 4
const val HOME_URL = "https://food.aut.ac.ir/"
const val LIB_URL = "https://digitallib.aut.ac.ir/dl/search/"
const val LMS_URL = "https://courses.aut.ac.ir/login/index.php"
const val CHAT_URL = "https://aut-week-chat.sam-smit-1998.workers.dev"

@Serializable
data class ImportedItem(
    val day: Int,
    val status: String = "",
    val color: String = "",
    val tip: String = "",
    val food: String = "",
    val date: String = "",
    val start: Int? = null,
    val end: Int? = null,
    val meal: String? = null
)

@Serializable
data class ImportedPlace(
    val id: String,
    val type: String,
    val name: String,
    val weeks: Map<Int, List<ImportedItem>> = emptyMap()
)

@Serializable
data class PersonalEvent(
    val id: Long,
    val kind: String = "me", // "me" or "class"
    val title: String,
    val day: Int,
    val start: Int,
    val end: Int
)

@Serializable
data class BookItem(
    val id: String,
    val title: String = "",
    val barcode: String = "",
    val loc: String = "",
    val loan: String = "",
    val days: Int? = null,
    val due: String = "",
    val late: String = "",
    val resv: Int = 0,
    val rc: Int? = null
)

@Serializable
data class RenewCount(
    val n: Int = 0
)

@Serializable
data class LibraryState(
    val connected: Boolean = false,
    val lastSync: Long = 0L,
    val books: List<BookItem> = emptyList(),
    val renew: Map<String, RenewCount> = emptyMap()
)

@Serializable
data class LmsItem(
    val id: String,
    val kind: String = "other", // "assign", "quiz", "exam", "other"
    val title: String = "",
    val course: String = "",
    val start: Long = 0L,
    val end: Long = 0L,
    val point: Boolean = false,
    val only: String = "", // "open", "close", ""
    val todo: Boolean? = null,
    val actionName: String = ""
)

@Serializable
data class LmsCourse(
    val id: String = "",
    val name: String = ""
)

@Serializable
data class LmsState(
    val connected: Boolean = false,
    val lastSync: Long = 0L,
    val items: List<LmsItem> = emptyList(),
    val courses: List<LmsCourse> = emptyList()
)

@Serializable
data class NoteReminder(
    val at: Long,
    val id: Int
)

@Serializable
data class EventNote(
    val text: String? = null,
    val remind: NoteReminder? = null
)

@Serializable
data class AutoSyncSettings(
    val food: Boolean = true,
    val lib: Boolean = false,
    val lms: Boolean = true
)

@Serializable
data class ChatConfig(
    val consent: Boolean = false,
    val token: String = "",
    val nick: String = ""
)

@Serializable
data class AppState(
    val connected: Boolean = false,
    val onboardingDismissed: Boolean = false,
    val lastSync: Long = 0L,
    val imports: List<ImportedPlace> = emptyList(),
    val personal: List<PersonalEvent> = emptyList(),
    val meals: Map<String, List<String>> = DEFAULT_MEALS,
    val week: Int = 0,
    val places: List<String> = DEFAULT_PLACES,
    val log: List<String> = emptyList(),
    val theme: String = ThemeMode.SYSTEM.key,
    val lib: LibraryState = LibraryState(),
    val lms: LmsState = LmsState(),
    val notes: Map<String, EventNote> = emptyMap(),
    val noteSeq: Int = 0,
    val auto: AutoSyncSettings = AutoSyncSettings(),
    val credUser: Map<String, String> = emptyMap(),
    val chat: ChatConfig = ChatConfig()
)

@Serializable
data class ChatMe(
    val nick: String = "",
    val remaining: Int = 0,
    val limit: Int = 100
)

@Serializable
data class ChatMessage(
    val id: Long,
    val nick: String,
    val text: String,
    val ts: Long
)

data class ScheduleEvent(
    val day: Int,
    val start: Int,
    val end: Int,
    val type: EventType,
    val title: String,
    val sub: String = "",
    val food: String = "",
    val status: String = "",
    val color: String = "",
    val tip: String = "",
    val personalId: Long? = null,
    val lmsItem: LmsItem? = null
)

data class LanePlacement(
    val lane: Int,
    val lanes: Int
)

data class FreeGap(
    val start: Int,
    val end: Int
)

enum class BookKind(val label: String) {
    BOOK("تمدید آنلاین ممکن است"),
    BOOK5("تمدید بعدی باید حضوری باشد"),
    LATE("دیرکرد")
}

data class BookInfo(
    val gregorianDue: LocalDate?,
    val daysLeft: Long?,
    val renewCount: Int,
    val kind: BookKind
)

data class BookDeadlineEntry(
    val book: BookItem,
    val info: BookInfo
)

data class LmsWeekResult(
    val timed: List<ScheduleEvent>,
    val allday: List<List<LmsItem>>
)
