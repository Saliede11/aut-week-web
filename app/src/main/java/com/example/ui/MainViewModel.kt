package com.example.ui

import android.app.Application
import android.webkit.WebView
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ChatRepository
import com.example.data.ChatUiState
import com.example.data.PortalSyncResult
import com.example.data.PortalSyncRunner
import com.example.data.ReminderScheduler
import com.example.data.SavedCredential
import com.example.data.ScheduleRepository
import com.example.data.SyncTarget
import com.example.domain.AppState
import com.example.domain.AppTab
import com.example.domain.EventNote
import com.example.domain.EventType
import com.example.domain.NoteReminder
import com.example.domain.PLACES
import com.example.domain.PersianCalendar
import com.example.domain.PersonalEvent
import com.example.domain.ScheduleEngine
import com.example.domain.ScheduleEvent
import com.example.domain.ThemeMode
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface ActiveSheet {
    data class EventDetail(val event: ScheduleEvent) : ActiveSheet
    data class BookDetail(val bookId: String) : ActiveSheet
    data class LmsDetail(val lmsId: String) : ActiveSheet
    data class DayDeadlines(val day: Int) : ActiveSheet
    data class AddPersonal(
        val day: Int,
        val startMin: Int,
        val endMin: Int,
        val isClass: Boolean = false
    ) : ActiveSheet
}

sealed interface SyncTask {
    data class Sync(val target: SyncTarget) : SyncTask
    data class Analyze(val target: SyncTarget) : SyncTask
}

data class UiControlState(
    val tab: AppTab = AppTab.WEEK,
    val selDay: Int = PersianCalendar.todayIdx(),
    val visibleTypes: Map<EventType, Boolean> = EventType.entries.associateWith { true },
    val foodBusy: Boolean = false,
    val foodNeedLogin: Boolean = false,
    val foodProgress: String = "",
    val foodNote: String = "",
    val libBusy: Boolean = false,
    val libNeedLogin: Boolean = false,
    val libProgress: String = "",
    val libNote: String = "",
    val lmsBusy: Boolean = false,
    val lmsNeedLogin: Boolean = false,
    val lmsProgress: String = "",
    val lmsNote: String = "",
    val anaBusy: Boolean = false,
    val anaNote: String = "",
    val showPastLms: Boolean = false,
    val showLog: Boolean = false,
    val foodLogoutArmed: Boolean = false,
    val libLogoutArmed: Boolean = false,
    val lmsLogoutArmed: Boolean = false,
    val credNotes: Map<String, String> = emptyMap(),
    val armedCaptureSource: String? = null,
    val loginTarget: SyncTarget? = null,
    val activeSheet: ActiveSheet? = null,
    val noteError: String = "",
    val needsNotifPermission: Boolean = false,
    val showConnectionGuide: Boolean = false,
    val guidedMode: Boolean = false,
    val lastConnectedHighlight: SyncTarget? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val repo = ScheduleRepository(application)
    private val reminderScheduler = ReminderScheduler(application)
    private val syncRunner = PortalSyncRunner(application)
    private val chatRepo = ChatRepository(repo, viewModelScope)

    val appState: StateFlow<AppState> = repo.appState.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = repo.currentPrefs()
    )

    private val _ui = MutableStateFlow(UiControlState())
    val ui: StateFlow<UiControlState> = _ui.asStateFlow()

    val chatState: StateFlow<ChatUiState> = chatRepo.state

    private val _activeSyncTask = MutableStateFlow<SyncTask?>(null)
    val activeSyncTask: StateFlow<SyncTask?> = _activeSyncTask.asStateFlow()

    private val syncQueue = ArrayDeque<SyncTarget>()
    private var logoutTimers = mutableMapOf<String, Job>()
    private var pendingReminderAction: (() -> Unit)? = null
    private var bootTriggered = false

    init {
        repo.addLog("نسخه اپ 1.0 (android)")
    }

    fun onAppReadyForBootSync() {
        if (bootTriggered) return
        bootTriggered = true
        val p = repo.currentPrefs()
        val list = mutableListOf<SyncTarget>()
        if (p.connected && p.auto.food && p.places.isNotEmpty()) list.add(SyncTarget.FOOD)
        if (p.lib.connected && p.auto.lib) list.add(SyncTarget.LIB)
        if (p.lms.connected && p.auto.lms) list.add(SyncTarget.LMS)
        enqueueTargets(list)
    }

    fun selectTab(tab: AppTab) {
        _ui.update { it.copy(tab = tab) }
        if (tab == AppTab.CHAT) {
            chatRepo.startIfEligible()
        } else {
            chatRepo.stop()
        }
    }

    fun onLifecycleForeground(foreground: Boolean) {
        if (!foreground) {
            chatRepo.stop()
        } else if (_ui.value.tab == AppTab.CHAT) {
            chatRepo.startIfEligible()
        }
    }

    fun selectDay(day: Int) {
        _ui.update { it.copy(selDay = day.coerceIn(0, 6)) }
    }

    fun goToDay(day: Int) {
        _ui.update { it.copy(selDay = day.coerceIn(0, 6), tab = AppTab.DAY) }
        chatRepo.stop()
    }

    fun setWeek(week: Int) {
        repo.setWeek(week)
    }

    fun toggleTypeVisibility(type: EventType) {
        _ui.update { cur ->
            val next = cur.visibleTypes.toMutableMap()
            next[type] = !(next[type] ?: true)
            cur.copy(visibleTypes = next)
        }
    }

    fun toggleThemeQuick() {
        val curMode = ThemeMode.fromKey(appState.value.theme)
        val next = when (curMode) {
            ThemeMode.DARK -> ThemeMode.LIGHT
            ThemeMode.LIGHT -> ThemeMode.DARK
            ThemeMode.SYSTEM -> ThemeMode.DARK
        }
        repo.setTheme(next)
    }

    fun setThemeMode(mode: ThemeMode) {
        repo.setTheme(mode)
    }

    fun dismissOnboarding() {
        _ui.update { it.copy(showConnectionGuide = false, guidedMode = false, lastConnectedHighlight = null) }
        repo.dismissOnboarding()
    }

    fun openConnectionGuide() {
        _ui.update { it.copy(showConnectionGuide = true, lastConnectedHighlight = null) }
    }

    fun closeConnectionGuide() {
        _ui.update { it.copy(showConnectionGuide = false, guidedMode = false, lastConnectedHighlight = null) }
        if (!appState.value.onboardingDismissed) {
            repo.dismissOnboarding()
        }
    }

    fun togglePlace(placeId: String, enabled: Boolean) {
        repo.togglePlace(placeId, enabled)
        _ui.update {
            it.copy(foodNote = if (enabled) "برای دیدن این مکان، به‌روزرسانی را بزنید." else "")
        }
    }

    fun updateMealTime(meal: String, start: String, end: String) {
        if (PersianCalendar.toMin(end) <= PersianCalendar.toMin(start)) return
        repo.updateMealTime(meal, start, end)
    }

    fun setAutoSync(source: String, enabled: Boolean) {
        repo.setAutoSync(source, enabled)
    }

    fun toggleCredentialCapture(source: String, enable: Boolean) {
        if (enable) {
            _ui.update { cur ->
                cur.copy(
                    armedCaptureSource = source,
                    credNotes = cur.credNotes + (source to "در صفحهٔ ورود، نام کاربری و رمز را بزنید و وارد شوید؛ سپس «ورود انجام شد»."),
                    loginTarget = if (source == "lms") SyncTarget.LMS else SyncTarget.FOOD
                )
            }
        } else {
            repo.vault.forget(source)
            repo.setCredUser(source, null)
            _ui.update { cur ->
                cur.copy(
                    armedCaptureSource = if (cur.armedCaptureSource == source) null else cur.armedCaptureSource,
                    credNotes = cur.credNotes + (source to "رمز ذخیره‌شده پاک شد.")
                )
            }
        }
    }

    fun onCredentialsCaptured(source: String, username: String, password: String, hasCaptcha: Boolean) {
        if (hasCaptcha) {
            _ui.update { cur ->
                cur.copy(
                    armedCaptureSource = null,
                    credNotes = cur.credNotes + (source to "این صفحهٔ ورود کد امنیتی دارد؛ رمز ذخیره نشد.")
                )
            }
            return
        }
        if (username.isNotBlank() && password.isNotBlank()) {
            val saved = repo.vault.save(source, username, password)
            if (saved) {
                repo.setCredUser(source, username)
                val sibling = when (source) {
                    "food" -> "lms"
                    "lms" -> "food"
                    else -> null
                }
                if (sibling != null && repo.vault.load(sibling) == null) {
                    if (repo.vault.save(sibling, username, password)) {
                        repo.setCredUser(sibling, username)
                    }
                }
                _ui.update { cur ->
                    cur.copy(
                        armedCaptureSource = null,
                        credNotes = cur.credNotes + (source to "رمز به‌صورت رمزنگاری‌شده در همین گوشی ذخیره شد؛ از این پس خودکار وارد می‌شود.")
                    )
                }
            } else {
                _ui.update { cur ->
                    cur.copy(
                        armedCaptureSource = null,
                        credNotes = cur.credNotes + (source to "رمز ذخیره نشد.")
                    )
                }
            }
        }
    }

    fun openLogin(target: SyncTarget, fromGuide: Boolean = false) {
        val captureSource = when (target) {
            SyncTarget.FOOD -> "food"
            SyncTarget.LMS -> "lms"
            SyncTarget.LIB -> null
        }
        _ui.update { cur ->
            val withTarget = when (target) {
                SyncTarget.FOOD -> cur.copy(foodNote = "", loginTarget = target)
                SyncTarget.LIB -> cur.copy(libNote = "", loginTarget = target)
                SyncTarget.LMS -> cur.copy(lmsNote = "", loginTarget = target)
            }
            withTarget.copy(
                armedCaptureSource = captureSource,
                showConnectionGuide = cur.showConnectionGuide || fromGuide,
                guidedMode = cur.guidedMode || fromGuide,
                lastConnectedHighlight = null
            )
        }
    }

    fun closeLogin(startSyncNow: Boolean) {
        val target = _ui.value.loginTarget
        _ui.update { it.copy(loginTarget = null, armedCaptureSource = null) }
        if (startSyncNow && target != null) {
            when (target) {
                SyncTarget.FOOD -> {
                    syncQueue.clear()
                    startSingleSync(SyncTarget.FOOD)
                }
                SyncTarget.LIB -> startSingleSync(SyncTarget.LIB)
                SyncTarget.LMS -> startSingleSync(SyncTarget.LMS)
            }
        }
    }

    fun refreshAll() {
        val st = appState.value
        val list = mutableListOf<SyncTarget>()
        if (st.connected) list.add(SyncTarget.FOOD)
        if (st.lib.connected) list.add(SyncTarget.LIB)
        if (st.lms.connected) list.add(SyncTarget.LMS)
        if (list.isEmpty()) {
            openLogin(SyncTarget.FOOD)
        } else {
            enqueueTargets(list)
        }
    }

    fun startSingleSync(target: SyncTarget) {
        enqueueTargets(listOf(target))
    }

    private fun enqueueTargets(targets: List<SyncTarget>) {
        if (targets.isEmpty()) return
        targets.forEach { t -> if (!syncQueue.contains(t)) syncQueue.addLast(t) }
        if (_activeSyncTask.value == null) {
            dispatchNextSync()
        }
    }

    private fun dispatchNextSync() {
        val next = syncQueue.removeFirstOrNull() ?: return
        if (next == SyncTarget.FOOD) {
            val activePlaces = PLACES.filter { appState.value.places.contains(it.id) }
            if (activePlaces.isEmpty()) {
                _ui.update { it.copy(foodNote = "حداقل یک مکان را در تنظیمات انتخاب کنید.") }
                dispatchNextSync()
                return
            }
            _ui.update { it.copy(foodBusy = true, foodNeedLogin = false, foodNote = "", foodProgress = "در حال اتصال به سایت…") }
        } else if (next == SyncTarget.LIB) {
            _ui.update { it.copy(libBusy = true, libNeedLogin = false, libNote = "", libProgress = "در حال اتصال به کتابخانه…") }
        } else {
            _ui.update { it.copy(lmsBusy = true, lmsNeedLogin = false, lmsNote = "", lmsProgress = "در حال اتصال به سامانهٔ درس‌ها…") }
        }
        _activeSyncTask.value = SyncTask.Sync(next)
    }

    fun startAnalyze(target: SyncTarget) {
        if (_activeSyncTask.value != null || _ui.value.anaBusy) return
        _ui.update { it.copy(anaBusy = true, anaNote = "در حال اتصال به ${target.label}…") }
        _activeSyncTask.value = SyncTask.Analyze(target)
    }

    suspend fun executeActiveTask(webView: WebView, task: SyncTask) {
        when (task) {
            is SyncTask.Sync -> {
                val activePlaces = PLACES.filter { appState.value.places.contains(it.id) }
                val cred: SavedCredential? = when (task.target) {
                    SyncTarget.FOOD -> repo.vault.load("food") ?: repo.vault.load("lms")
                    SyncTarget.LMS -> repo.vault.load("lms") ?: repo.vault.load("food")
                    SyncTarget.LIB -> null
                }
                val res = syncRunner.runSync(webView, task.target, activePlaces, cred) { prog ->
                    _ui.update { cur ->
                        when (task.target) {
                            SyncTarget.FOOD -> cur.copy(foodProgress = prog)
                            SyncTarget.LIB -> cur.copy(libProgress = prog)
                            SyncTarget.LMS -> cur.copy(lmsProgress = prog)
                        }
                    }
                }
                handleSyncResult(res)
                _activeSyncTask.value = null
                delay(250)
                dispatchNextSync()
            }
            is SyncTask.Analyze -> {
                val res = syncRunner.runAnalyze(webView, task.target) { prog ->
                    _ui.update { it.copy(anaNote = prog) }
                }
                handleAnalyzeResult(res)
                _activeSyncTask.value = null
            }
        }
    }

    private suspend fun handleSyncResult(res: PortalSyncResult) {
        when (res) {
            is PortalSyncResult.FoodSuccess -> {
                res.errors.forEach { repo.addLog(it) }
                res.unknownColors.forEach { repo.addLog("رنگ ناشناخته در جدول: $it") }
                val total = res.places.sumOf { (it.weeks[0]?.size ?: 0) + (it.weeks[1]?.size ?: 0) }
                repo.addLog("به‌روزرسانی انجام شد: ${res.places.size} مکان، $total رزرو")
                repo.saveFoodSync(res.places, res.syncedAt)
                _ui.update {
                    it.copy(
                        foodBusy = false,
                        foodNeedLogin = false,
                        foodProgress = "",
                        foodNote = if (res.errors.isNotEmpty()) "بعضی مکان‌ها خوانده نشد" else if (res.places.isEmpty()) "چیزی خوانده نشد." else "",
                        lastConnectedHighlight = if (it.guidedMode || it.showConnectionGuide) SyncTarget.FOOD else it.lastConnectedHighlight
                    )
                }
            }
            is PortalSyncResult.LibSuccess -> {
                repo.addLog("کتابخانه: ${res.books.size} کتاب" + if (res.renewKey != null) " · شمارندهٔ تمدید: ${res.renewKey}" else " · شمارندهٔ تمدید در سایت پیدا نشد")
                repo.saveLibrarySync(res.books, res.syncedAt)
                _ui.update {
                    it.copy(
                        libBusy = false,
                        libNeedLogin = false,
                        libProgress = "",
                        libNote = "",
                        lastConnectedHighlight = if (it.guidedMode || it.showConnectionGuide) SyncTarget.LIB else it.lastConnectedHighlight
                    )
                }
            }
            is PortalSyncResult.LmsSuccess -> {
                res.errors.forEach { repo.addLog("سامانهٔ درس‌ها: $it") }
                repo.addLog("سامانهٔ درس‌ها: ${res.items.size} مورد، ${res.courses.size} درس، ماه‌ها: ${res.months.joinToString(",")}")
                repo.saveLmsSync(res.items, res.courses, res.syncedAt)
                _ui.update {
                    it.copy(
                        lmsBusy = false,
                        lmsNeedLogin = false,
                        lmsProgress = "",
                        lmsNote = if (res.errors.isNotEmpty()) "بعضی بخش‌ها خوانده نشد" else "",
                        lastConnectedHighlight = if (it.guidedMode || it.showConnectionGuide) SyncTarget.LMS else it.lastConnectedHighlight
                    )
                }
            }
            is PortalSyncResult.NeedLogin -> {
                repo.addLog("نیاز به ورود (${res.target.name}): ${res.detail}")
                _ui.update { cur ->
                    when (res.target) {
                        SyncTarget.FOOD -> cur.copy(foodBusy = false, foodNeedLogin = true, foodProgress = "", foodNote = "ورود تأیید نشد. دوباره وارد شوید و به صفحه رزرو غذا برسید.")
                        SyncTarget.LIB -> cur.copy(libBusy = false, libNeedLogin = true, libProgress = "", libNote = "ورود کتابخانه تأیید نشد. دوباره وارد شوید.")
                        SyncTarget.LMS -> cur.copy(lmsBusy = false, lmsNeedLogin = true, lmsProgress = "", lmsNote = "ورود تأیید نشد. دوباره وارد شوید.")
                    }
                }
            }
            is PortalSyncResult.Failure -> {
                repo.addLog("خطا (${res.target.name}): ${res.detail}")
                _ui.update { cur ->
                    when (res.target) {
                        SyncTarget.FOOD -> cur.copy(foodBusy = false, foodProgress = "", foodNote = res.detail)
                        SyncTarget.LIB -> cur.copy(libBusy = false, libProgress = "", libNote = res.detail)
                        SyncTarget.LMS -> cur.copy(lmsBusy = false, lmsProgress = "", lmsNote = res.detail)
                    }
                }
            }
            is PortalSyncResult.AnalyzeSuccess -> Unit
        }
    }

    private fun handleAnalyzeResult(res: PortalSyncResult) {
        when (res) {
            is PortalSyncResult.AnalyzeSuccess -> {
                val kb = maxOf(1, (res.bytes + 512) / 1024)
                repo.addLog("گزارش تحلیل ذخیره شد: ${res.fileName}")
                _ui.update {
                    it.copy(
                        anaBusy = false,
                        anaNote = "گزارش ذخیره شد: ${res.fileName} (${PersianCalendar.faDigits(kb)} کیلوبایت) ${res.locationLabel}. آن را برای پشتیبان بفرستید."
                    )
                }
            }
            is PortalSyncResult.Failure -> {
                repo.addLog("خطای تحلیل: ${res.detail}")
                _ui.update { it.copy(anaBusy = false, anaNote = "خطا: ${res.detail}") }
            }
            else -> _ui.update { it.copy(anaBusy = false) }
        }
    }

    fun onLogoutClick(target: SyncTarget) {
        val key = target.name
        val armed = when (target) {
            SyncTarget.FOOD -> _ui.value.foodLogoutArmed
            SyncTarget.LIB -> _ui.value.libLogoutArmed
            SyncTarget.LMS -> _ui.value.lmsLogoutArmed
        }
        if (!armed) {
            setLogoutArmed(target, true)
            logoutTimers[key]?.cancel()
            logoutTimers[key] = viewModelScope.launch {
                delay(3500)
                setLogoutArmed(target, false)
            }
            return
        }
        logoutTimers[key]?.cancel()
        setLogoutArmed(target, false)
        viewModelScope.launch {
            when (target) {
                SyncTarget.FOOD -> {
                    syncRunner.logoutCookies(if (appState.value.lib.connected) "food" else "all")
                    repo.logoutFood()
                    _ui.update { it.copy(foodNeedLogin = false, foodNote = "", foodBusy = false) }
                }
                SyncTarget.LIB -> {
                    syncRunner.logoutCookies("lib")
                    repo.logoutLibrary()
                    _ui.update { it.copy(libNeedLogin = false, libNote = "", libBusy = false) }
                }
                SyncTarget.LMS -> {
                    syncRunner.logoutCookies("lms")
                    repo.logoutLms()
                    _ui.update { it.copy(lmsNeedLogin = false, lmsNote = "", lmsBusy = false) }
                }
            }
        }
    }

    private fun setLogoutArmed(target: SyncTarget, armed: Boolean) {
        _ui.update { cur ->
            when (target) {
                SyncTarget.FOOD -> cur.copy(foodLogoutArmed = armed)
                SyncTarget.LIB -> cur.copy(libLogoutArmed = armed)
                SyncTarget.LMS -> cur.copy(lmsLogoutArmed = armed)
            }
        }
    }

    fun togglePastLms() = _ui.update { it.copy(showPastLms = !it.showPastLms) }
    fun toggleLog() = _ui.update { it.copy(showLog = !it.showLog) }

    fun openSheet(sheet: ActiveSheet) {
        _ui.update { it.copy(activeSheet = sheet, noteError = "") }
    }

    fun closeSheet() {
        _ui.update { it.copy(activeSheet = null, noteError = "") }
    }

    fun addPersonalEvent(title: String, day: Int, start: Int, end: Int, isClass: Boolean) {
        viewModelScope.launch {
            repo.addPersonalEvent(
                PersonalEvent(
                    id = System.currentTimeMillis(),
                    kind = if (isClass) "class" else "me",
                    title = title.trim(),
                    day = day,
                    start = start,
                    end = end
                )
            )
            closeSheet()
        }
    }

    fun deletePersonalEvent(id: Long) {
        viewModelScope.launch {
            repo.deletePersonalEvent(id)
            closeSheet()
        }
    }

    fun adjustBookRenew(bookId: String, delta: Int) {
        viewModelScope.launch {
            repo.adjustBookRenew(bookId, delta)
        }
    }

    fun saveNoteText(key: String, title: String, text: String) {
        viewModelScope.launch {
            val trimmed = text.trim()
            val cur = appState.value.notes[key]
            val nextText = trimmed.ifEmpty { null }
            val next = if (nextText == null && cur?.remind == null) null else EventNote(text = nextText, remind = cur?.remind)
            repo.saveNote(key, next)
            val rem = cur?.remind
            if (rem != null && rem.at > System.currentTimeMillis()) {
                reminderScheduler.schedule(rem.id, rem.at, title, nextText?.take(140) ?: "یادآوری فعالیت")
            }
        }
    }

    fun scheduleReminder(key: String, title: String, noteText: String, atMillis: Long) {
        if (atMillis <= System.currentTimeMillis()) {
            _ui.update { it.copy(noteError = "این زمان گذشته است. زمان دیگری انتخاب کنید.") }
            return
        }
        val cur = appState.value.notes[key]
        val remId = cur?.remind?.id ?: repo.nextNoteSeq()
        val body = noteText.trim().take(140).ifEmpty { "یادآوری فعالیت" }
        val status = reminderScheduler.schedule(remId, atMillis, title, body)
        when (status) {
            "ok" -> {
                viewModelScope.launch {
                    val next = EventNote(text = noteText.trim().ifEmpty { null }, remind = NoteReminder(atMillis, remId))
                    repo.saveNote(key, next)
                    _ui.update { it.copy(noteError = "") }
                }
            }
            "perm" -> {
                pendingReminderAction = { scheduleReminder(key, title, noteText, atMillis) }
                _ui.update {
                    it.copy(
                        needsNotifPermission = true,
                        noteError = "اجازهٔ اعلان را بدهید؛ بعد خودکار تنظیم می‌شود."
                    )
                }
            }
            "past" -> _ui.update { it.copy(noteError = "این زمان گذشته است.") }
            else -> _ui.update { it.copy(noteError = "تنظیم یادآوری ممکن نشد.") }
        }
    }

    fun cancelReminder(key: String) {
        val cur = appState.value.notes[key] ?: return
        cur.remind?.let { reminderScheduler.cancel(it.id) }
        viewModelScope.launch {
            val next = if (cur.text.isNullOrBlank()) null else EventNote(text = cur.text, remind = null)
            repo.saveNote(key, next)
            _ui.update { it.copy(noteError = "") }
        }
    }

    fun onNotificationPermissionResult(granted: Boolean) {
        _ui.update { it.copy(needsNotifPermission = false) }
        val pending = pendingReminderAction
        pendingReminderAction = null
        if (granted && pending != null) {
            pending.invoke()
        } else if (!granted) {
            _ui.update {
                it.copy(noteError = "بدون اجازهٔ اعلان یادآوری کار نمی‌کند. از تنظیمات گوشی اجازه بدهید.")
            }
        }
    }

    // Chat actions
    fun acceptChatConsent() {
        repo.setChatConsent(true)
        chatRepo.startIfEligible()
    }

    fun retryChat() {
        chatRepo.stop()
        chatRepo.startIfEligible()
    }

    fun setChatNick(nick: String) = chatRepo.setNick(nick)
    fun sendChatMessage(text: String, onSent: () -> Unit) = chatRepo.sendMessage(text, onSent)
    fun reportChatMessage(id: Long) = chatRepo.reportMessage(id)
    fun forgetChat() = chatRepo.forgetChat()

    override fun onCleared() {
        super.onCleared()
        chatRepo.stop()
    }
}
