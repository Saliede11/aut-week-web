package com.example.data

import android.content.Context
import android.content.SharedPreferences
import com.example.domain.AppState
import com.example.domain.AutoSyncSettings
import com.example.domain.BookItem
import com.example.domain.ChatConfig
import com.example.domain.DEFAULT_MEALS
import com.example.domain.DEFAULT_PLACES
import com.example.domain.EventNote
import com.example.domain.ImportedItem
import com.example.domain.ImportedPlace
import com.example.domain.LibraryState
import com.example.domain.LmsCourse
import com.example.domain.LmsItem
import com.example.domain.LmsState
import com.example.domain.NoteReminder
import com.example.domain.PersonalEvent
import com.example.domain.RenewCount
import com.example.domain.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.ZoneId

@Serializable
private data class PrefsSnapshot(
    val connected: Boolean = false,
    val onboardingDismissed: Boolean = false,
    val lastSync: Long = 0L,
    val meals: Map<String, List<String>> = DEFAULT_MEALS,
    val week: Int = 0,
    val places: List<String> = DEFAULT_PLACES,
    val log: List<String> = emptyList(),
    val theme: String = ThemeMode.SYSTEM.key,
    val libConnected: Boolean = false,
    val libLastSync: Long = 0L,
    val lmsConnected: Boolean = false,
    val lmsLastSync: Long = 0L,
    val noteSeq: Int = 0,
    val auto: AutoSyncSettings = AutoSyncSettings(),
    val credUser: Map<String, String> = emptyMap(),
    val chat: ChatConfig = ChatConfig()
)

class ScheduleRepository(context: Context) {
    private val db = AppDatabase.getInstance(context)
    private val personalDao = db.personalEventDao()
    private val noteDao = db.eventNoteDao()
    private val placeDao = db.importedPlaceDao()
    private val bookDao = db.bookDao()
    private val lmsDao = db.lmsDao()
    private val prefs: SharedPreferences = context.getSharedPreferences("aut_week_prefs", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    val vault = CredentialVault(context)

    private val prefsFlow = MutableStateFlow(loadPrefs())

    private fun loadPrefs(): PrefsSnapshot {
        val raw = prefs.getString("snapshot", null) ?: return PrefsSnapshot()
        return runCatching { json.decodeFromString(PrefsSnapshot.serializer(), raw) }
            .getOrDefault(PrefsSnapshot())
    }

    private fun savePrefs(transform: (PrefsSnapshot) -> PrefsSnapshot) {
        prefsFlow.update { cur ->
            val next = transform(cur)
            prefs.edit().putString("snapshot", json.encodeToString(PrefsSnapshot.serializer(), next)).apply()
            next
        }
    }

    private val weeksMapSerializer = MapSerializer(Int.serializer(), ListSerializer(ImportedItem.serializer()))

    @Suppress("UNCHECKED_CAST")
    val appState: Flow<AppState> = combine(
        listOf(
            prefsFlow,
            personalDao.observeAll(),
            noteDao.observeAll(),
            placeDao.observeAll(),
            bookDao.observeAll(),
            lmsDao.observeItems(),
            lmsDao.observeCourses()
        )
    ) { arr ->
        val p = arr[0] as PrefsSnapshot
        val personal = arr[1] as List<PersonalEventEntity>
        val notes = arr[2] as List<EventNoteEntity>
        val places = arr[3] as List<ImportedPlaceEntity>
        val books = arr[4] as List<BookEntity>
        val lmsItems = arr[5] as List<LmsItemEntity>
        val lmsCourses = arr[6] as List<LmsCourseEntity>

        val mappedImports = places.map { ent ->
            val weeks = runCatching {
                json.decodeFromString(weeksMapSerializer, ent.weeksJson)
            }.getOrDefault(emptyMap())
            ImportedPlace(id = ent.id, type = ent.type, name = ent.name, weeks = weeks)
        }

        val renewMap = books.associate { b -> b.id to RenewCount(b.manualRenewCount) }
        val mappedBooks = books.map { b ->
            BookItem(
                id = b.id, title = b.title, barcode = b.barcode, loc = b.loc,
                loan = b.loan, days = b.days, due = b.due, late = b.late,
                resv = b.resv, rc = b.rc
            )
        }

        val mappedNotes = notes.associate { n ->
            n.eventKey to EventNote(
                text = n.text,
                remind = if (n.remindAt != null && n.remindId != null) NoteReminder(n.remindAt, n.remindId) else null
            )
        }

        AppState(
            connected = p.connected,
            onboardingDismissed = p.onboardingDismissed,
            lastSync = p.lastSync,
            imports = mappedImports,
            personal = personal.map {
                PersonalEvent(id = it.id, kind = it.kind, title = it.title, day = it.day, start = it.start, end = it.end)
            },
            meals = p.meals,
            week = p.week,
            places = p.places,
            log = p.log,
            theme = p.theme,
            lib = LibraryState(
                connected = p.libConnected,
                lastSync = p.libLastSync,
                books = mappedBooks,
                renew = renewMap
            ),
            lms = LmsState(
                connected = p.lmsConnected,
                lastSync = p.lmsLastSync,
                items = lmsItems.map {
                    LmsItem(
                        id = it.id, kind = it.kind, title = it.title, course = it.course,
                        start = it.start, end = it.end, point = it.point, only = it.only,
                        todo = it.todo, actionName = it.actionName
                    )
                },
                courses = lmsCourses.map { LmsCourse(id = it.courseId, name = it.name) }
            ),
            notes = mappedNotes,
            noteSeq = p.noteSeq,
            auto = p.auto,
            credUser = p.credUser,
            chat = p.chat
        )
    }

    fun currentPrefs(): AppState {
        val p = prefsFlow.value
        return AppState(
            connected = p.connected,
            onboardingDismissed = p.onboardingDismissed,
            lastSync = p.lastSync,
            meals = p.meals,
            week = p.week,
            places = p.places,
            log = p.log,
            theme = p.theme,
            lib = LibraryState(connected = p.libConnected, lastSync = p.libLastSync),
            lms = LmsState(connected = p.lmsConnected, lastSync = p.lmsLastSync),
            noteSeq = p.noteSeq,
            auto = p.auto,
            credUser = p.credUser,
            chat = p.chat
        )
    }

    fun addLog(msg: String) {
        val dt = Instant.ofEpochMilli(System.currentTimeMillis()).atZone(ZoneId.systemDefault())
        val line = "%02d:%02d:%02d %s".format(dt.hour, dt.minute, dt.second, msg.take(300))
        savePrefs { cur ->
            val nextLog = (cur.log + line).takeLast(80)
            cur.copy(log = nextLog)
        }
    }

    fun setTheme(mode: ThemeMode) = savePrefs { it.copy(theme = mode.key) }
    fun setWeek(week: Int) = savePrefs { it.copy(week = week.coerceIn(0, 1)) }
    fun dismissOnboarding() = savePrefs { it.copy(onboardingDismissed = true) }

    fun togglePlace(placeId: String, enabled: Boolean) {
        savePrefs { cur ->
            val list = if (enabled) (cur.places + placeId).distinct() else cur.places.filter { it != placeId }
            cur.copy(places = list)
        }
    }

    fun updateMealTime(meal: String, start: String, end: String) {
        savePrefs { cur ->
            val nextMeals = cur.meals.toMutableMap()
            nextMeals[meal] = listOf(start, end)
            cur.copy(meals = nextMeals)
        }
    }

    fun setAutoSync(source: String, enabled: Boolean) {
        savePrefs { cur ->
            val nextAuto = when (source) {
                "food" -> cur.auto.copy(food = enabled)
                "lib" -> cur.auto.copy(lib = enabled)
                "lms" -> cur.auto.copy(lms = enabled)
                else -> cur.auto
            }
            cur.copy(auto = nextAuto)
        }
    }

    fun setCredUser(source: String, username: String?) {
        savePrefs { cur ->
            val next = cur.credUser.toMutableMap()
            if (username.isNullOrBlank()) next.remove(source) else next[source] = username
            cur.copy(credUser = next)
        }
    }

    fun setChatConsent(consent: Boolean) {
        savePrefs { it.copy(chat = it.chat.copy(consent = consent)) }
    }

    fun setChatToken(token: String) {
        savePrefs { it.copy(chat = it.chat.copy(token = token)) }
    }

    fun setChatNick(nick: String) {
        savePrefs { it.copy(chat = it.chat.copy(nick = nick)) }
    }

    fun resetChat() {
        savePrefs { it.copy(chat = ChatConfig()) }
    }

    fun nextNoteSeq(): Int {
        var nextId = 1
        savePrefs { cur ->
            nextId = cur.noteSeq + 1
            cur.copy(noteSeq = nextId)
        }
        return nextId
    }

    suspend fun addPersonalEvent(ev: PersonalEvent) {
        personalDao.insert(
            PersonalEventEntity(
                id = ev.id, kind = ev.kind, title = ev.title,
                day = ev.day, start = ev.start, end = ev.end
            )
        )
    }

    suspend fun deletePersonalEvent(id: Long) {
        personalDao.deleteById(id)
    }

    suspend fun saveNote(key: String, note: EventNote?) {
        if (note == null || (note.text.isNullOrBlank() && note.remind == null)) {
            noteDao.deleteByKey(key)
        } else {
            noteDao.upsert(
                EventNoteEntity(
                    eventKey = key,
                    text = note.text,
                    remindAt = note.remind?.at,
                    remindId = note.remind?.id
                )
            )
        }
    }

    suspend fun saveFoodSync(imports: List<ImportedPlace>, syncedAt: Long) {
        val entities = imports.map { imp ->
            ImportedPlaceEntity(
                id = imp.id,
                type = imp.type,
                name = imp.name,
                weeksJson = json.encodeToString(weeksMapSerializer, imp.weeks)
            )
        }
        placeDao.replaceAll(entities)
        if (imports.isNotEmpty()) {
            savePrefs { it.copy(connected = true, onboardingDismissed = true, lastSync = syncedAt) }
        } else {
            savePrefs { it.copy(lastSync = syncedAt) }
        }
    }

    suspend fun logoutFood() {
        placeDao.clearAll()
        vault.forget("food")
        savePrefs { cur ->
            val creds = cur.credUser.toMutableMap().apply { remove("food") }
            cur.copy(connected = false, lastSync = 0L, credUser = creds)
        }
    }

    suspend fun saveLibrarySync(books: List<BookItem>, syncedAt: Long) {
        val oldMap = bookDao.getAllOnce().associateBy { it.id }
        val entities = books.map { b ->
            val old = oldMap[b.id]
            var n = old?.manualRenewCount ?: 0
            if (old != null && b.rc == null && b.due.isNotBlank() && old.due.isNotBlank() && b.due > old.due) {
                n++
                addLog("مهلت کتاب بیشتر شد؛ یک تمدید ثبت شد")
            }
            BookEntity(
                id = b.id, title = b.title, barcode = b.barcode, loc = b.loc,
                loan = b.loan, days = b.days, due = b.due, late = b.late,
                resv = b.resv, rc = b.rc, manualRenewCount = n
            )
        }
        bookDao.replaceAll(entities)
        savePrefs { it.copy(libConnected = true, libLastSync = syncedAt) }
    }

    suspend fun adjustBookRenew(bookId: String, delta: Int) {
        val cur = bookDao.getAllOnce().firstOrNull { it.id == bookId } ?: return
        val next = (cur.manualRenewCount + delta).coerceIn(0, 9)
        bookDao.updateManualRenew(bookId, next)
    }

    suspend fun logoutLibrary() {
        bookDao.clearAll()
        savePrefs { it.copy(libConnected = false, libLastSync = 0L) }
    }

    suspend fun saveLmsSync(items: List<LmsItem>, courses: List<LmsCourse>, syncedAt: Long) {
        val itemEntities = items.map {
            LmsItemEntity(
                id = it.id, kind = it.kind, title = it.title, course = it.course,
                start = it.start, end = it.end, point = it.point, only = it.only,
                todo = it.todo, actionName = it.actionName
            )
        }
        val courseEntities = courses.mapIndexed { idx, c ->
            LmsCourseEntity(
                keyId = c.id.ifBlank { "c_${idx}_${c.name.hashCode()}" },
                courseId = c.id,
                name = c.name
            )
        }
        lmsDao.replaceAll(itemEntities, courseEntities)
        savePrefs { it.copy(lmsConnected = true, lmsLastSync = syncedAt) }
    }

    suspend fun logoutLms() {
        lmsDao.clearItems()
        lmsDao.clearCourses()
        vault.forget("lms")
        savePrefs { cur ->
            val creds = cur.credUser.toMutableMap().apply { remove("lms") }
            cur.copy(lmsConnected = false, lmsLastSync = 0L, credUser = creds)
        }
    }
}
