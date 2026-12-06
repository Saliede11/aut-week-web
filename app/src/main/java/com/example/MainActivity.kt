package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.SyncTarget
import com.example.domain.AppTab
import com.example.domain.PersianCalendar
import com.example.domain.ScheduleEngine
import com.example.domain.ThemeMode
import com.example.ui.ActiveSheet
import com.example.ui.MainViewModel
import com.example.ui.components.ActiveSheetHost
import com.example.ui.components.ConnectionGuideOverlay
import com.example.ui.components.PortalLoginDialog
import com.example.ui.components.PortalSyncWebViewHost
import com.example.ui.screens.BooksScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.DayScreen
import com.example.ui.screens.LmsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.WeekScreen
import com.example.ui.theme.AutWeekTheme
import com.example.ui.theme.LocalAutColors

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AutWeekRoot()
        }
    }
}

@Composable
private fun AutWeekRoot(vm: MainViewModel = viewModel()) {
    val state by vm.appState.collectAsStateWithLifecycle()
    val ui by vm.ui.collectAsStateWithLifecycle()
    val chatState by vm.chatState.collectAsStateWithLifecycle()
    val activeSyncTask by vm.activeSyncTask.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        vm.onNotificationPermissionResult(granted)
    }

    LaunchedEffect(ui.needsNotifPermission) {
        if (ui.needsNotifPermission) {
            if (Build.VERSION.SDK_INT >= 33) {
                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                vm.onNotificationPermissionResult(true)
            }
        }
    }

    LaunchedEffect(Unit) {
        vm.onAppReadyForBootSync()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> vm.onLifecycleForeground(true)
                Lifecycle.Event.ON_PAUSE -> vm.onLifecycleForeground(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    if (ui.tab != AppTab.WEEK) {
        BackHandler {
            vm.selectTab(AppTab.WEEK)
        }
    }

    AutWeekTheme(themeMode = ThemeMode.fromKey(state.theme)) {
        val colors = LocalAutColors.current
        val weekWin = PersianCalendar.weekInfo(state.week)
        val headerTitle = when (ui.tab) {
            AppTab.WEEK -> "برنامه هفتگی"
            AppTab.DAY -> PersianCalendar.DAYS[ui.selDay]
            AppTab.LMS -> "درس‌ها"
            AppTab.BOOKS -> "کتاب‌ها"
            AppTab.CHAT -> "چت"
            AppTab.SETTINGS -> "تنظیمات"
        }
        val headerSubtitle = when (ui.tab) {
            AppTab.WEEK -> "${PersianCalendar.pfDayMonth(weekWin.days.first())} تا ${PersianCalendar.pfDayMonth(weekWin.days.last())}"
            AppTab.DAY -> PersianCalendar.pfDayMonth(weekWin.days[ui.selDay])
            else -> ""
        }
        val showRefresh = (state.connected || state.lib.connected || state.lms.connected) &&
            ui.tab != AppTab.SETTINGS && ui.tab != AppTab.CHAT
        val anyBusy = ui.foodBusy || ui.libBusy || ui.lmsBusy
        val showFab = ui.tab == AppTab.WEEK || ui.tab == AppTab.DAY

        val spinTransition = rememberInfiniteTransition(label = "refresh_spin")
        val spinAngle by spinTransition.animateFloat(
            initialValue = 0f,
            targetValue = -360f,
            animationSpec = infiniteRepeatable(
                animation = tween(900, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "refresh_angle"
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.bg)
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useRail = maxWidth >= 600.dp

                Row(modifier = Modifier.fillMaxSize()) {
                    if (useRail) {
                        NavigationRail(
                            containerColor = colors.surface,
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            AppTab.entries.forEach { t ->
                                val selected = ui.tab == t
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { vm.selectTab(t) },
                                    icon = { TabIcon(t, selected) },
                                    label = { Text(t.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = colors.accent,
                                        selectedTextColor = colors.accent,
                                        indicatorColor = colors.accent.copy(alpha = 0.16f),
                                        unselectedIconColor = colors.muted,
                                        unselectedTextColor = colors.muted
                                    ),
                                    modifier = Modifier.testTag("tab_${t.key}")
                                )
                            }
                        }
                    }

                    Scaffold(
                        modifier = Modifier.weight(1f),
                        containerColor = colors.bg,
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        topBar = {
                            Surface(
                                color = colors.bg,
                                shadowElevation = 0.dp,
                                border = BorderStroke(0.5.dp, colors.lineSoft)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .statusBarsPadding()
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = headerTitle,
                                            style = MaterialTheme.typography.headlineSmall,
                                            color = colors.ink,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (headerSubtitle.isNotBlank()) {
                                            Text(
                                                text = headerSubtitle,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colors.muted
                                            )
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Surface(
                                            shape = CircleShape,
                                            color = colors.surface,
                                            border = BorderStroke(1.dp, colors.line)
                                        ) {
                                            IconButton(
                                                onClick = { vm.toggleThemeQuick() },
                                                modifier = Modifier
                                                    .size(44.dp)
                                                    .testTag("header_theme_button")
                                            ) {
                                                Icon(
                                                    imageVector = if (colors.isDark) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                                                    contentDescription = "تغییر تم",
                                                    tint = colors.ink,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                        if (showRefresh) {
                                            Surface(
                                                shape = CircleShape,
                                                color = colors.surface,
                                                border = BorderStroke(1.dp, colors.line)
                                            ) {
                                                IconButton(
                                                    onClick = { vm.refreshAll() },
                                                    modifier = Modifier
                                                        .size(44.dp)
                                                        .testTag("header_refresh_button")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.Refresh,
                                                        contentDescription = "به‌روزرسانی از سایت",
                                                        tint = colors.ink,
                                                        modifier = Modifier
                                                            .size(20.dp)
                                                            .then(if (anyBusy) Modifier.rotate(spinAngle) else Modifier)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        },
                        bottomBar = {
                            if (!useRail) {
                                Surface(
                                    color = colors.surface,
                                    border = BorderStroke(0.5.dp, colors.line)
                                ) {
                                    NavigationBar(
                                        containerColor = colors.surface,
                                        tonalElevation = 0.dp
                                    ) {
                                        AppTab.entries.forEach { t ->
                                            val selected = ui.tab == t
                                            NavigationBarItem(
                                                selected = selected,
                                                onClick = { vm.selectTab(t) },
                                                icon = { TabIcon(t, selected) },
                                                label = {
                                                    Text(
                                                        text = t.label,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                },
                                                colors = NavigationBarItemDefaults.colors(
                                                    selectedIconColor = colors.accent,
                                                    selectedTextColor = colors.accent,
                                                    indicatorColor = colors.accentContainer,
                                                    unselectedIconColor = colors.muted,
                                                    unselectedTextColor = colors.muted
                                                ),
                                                modifier = Modifier.testTag("tab_${t.key}")
                                            )
                                        }
                                    }
                                }
                            }
                        },
                        floatingActionButton = {
                            if (showFab) {
                                FloatingActionButton(
                                    onClick = {
                                        val day = if (ui.tab == AppTab.DAY) ui.selDay else PersianCalendar.todayIdx()
                                        vm.openSheet(ActiveSheet.AddPersonal(day, 10 * 60, 11 * 60 + 30, isClass = false))
                                    },
                                    shape = RoundedCornerShape(16.dp),
                                    containerColor = colors.accent,
                                    contentColor = colors.accentInk,
                                    modifier = Modifier.testTag("add_personal_fab")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Add,
                                        contentDescription = "افزودن به برنامه شخصی"
                                    )
                                }
                            }
                        }
                    ) { innerPadding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .widthIn(max = 600.dp)
                                    .fillMaxWidth()
                            ) {
                                when (ui.tab) {
                                    AppTab.WEEK -> WeekScreen(
                                        state = state,
                                        ui = ui,
                                        onGoSettings = { vm.selectTab(AppTab.SETTINGS) },
                                        onGoLms = { vm.selectTab(AppTab.LMS) },
                                        onGoBooks = { vm.selectTab(AppTab.BOOKS) },
                                        onRelogin = { vm.openLogin(SyncTarget.FOOD) },
                                        onSelectWeek = { vm.setWeek(it) },
                                        onToggleType = { vm.toggleTypeVisibility(it) },
                                        onGoToDay = { vm.goToDay(it) },
                                        onEventClick = { ev ->
                                            if (ev.lmsItem != null) {
                                                vm.openSheet(ActiveSheet.LmsDetail(ev.lmsItem.id))
                                            } else {
                                                vm.openSheet(ActiveSheet.EventDetail(ev))
                                            }
                                        },
                                        onDayDeadlinesClick = { d ->
                                            val books = ScheduleEngine.deadlines(state)[d]
                                            val wins = ScheduleEngine.lmsWeek(state).allday[d]
                                            when {
                                                books.size == 1 && wins.isEmpty() -> vm.openSheet(ActiveSheet.BookDetail(books[0].book.id))
                                                wins.size == 1 && books.isEmpty() -> vm.openSheet(ActiveSheet.LmsDetail(wins[0].id))
                                                else -> vm.openSheet(ActiveSheet.DayDeadlines(d))
                                            }
                                        }
                                    )
                                    AppTab.DAY -> DayScreen(
                                        state = state,
                                        ui = ui,
                                        onRelogin = { vm.openLogin(SyncTarget.FOOD) },
                                        onSelectWeek = { vm.setWeek(it) },
                                        onSelectDay = { vm.selectDay(it) },
                                        onEventClick = { ev ->
                                            if (ev.lmsItem != null) {
                                                vm.openSheet(ActiveSheet.LmsDetail(ev.lmsItem.id))
                                            } else {
                                                vm.openSheet(ActiveSheet.EventDetail(ev))
                                            }
                                        },
                                        onGapClick = { start, end ->
                                            vm.openSheet(ActiveSheet.AddPersonal(ui.selDay, start, end, isClass = false))
                                        },
                                        onBookClick = { vm.openSheet(ActiveSheet.BookDetail(it)) },
                                        onLmsClick = { vm.openSheet(ActiveSheet.LmsDetail(it)) }
                                    )
                                    AppTab.LMS -> LmsScreen(
                                        state = state,
                                        ui = ui,
                                        onLmsLogin = { vm.openLogin(SyncTarget.LMS) },
                                        onLmsClick = { vm.openSheet(ActiveSheet.LmsDetail(it)) },
                                        onTogglePast = { vm.togglePastLms() },
                                        onAddClass = {
                                            vm.openSheet(
                                                ActiveSheet.AddPersonal(
                                                    day = PersianCalendar.todayIdx(),
                                                    startMin = 8 * 60,
                                                    endMin = 9 * 60 + 30,
                                                    isClass = true
                                                )
                                            )
                                        },
                                        onDeletePersonal = { vm.deletePersonalEvent(it) }
                                    )
                                    AppTab.BOOKS -> BooksScreen(
                                        state = state,
                                        ui = ui,
                                        onLibLogin = { vm.openLogin(SyncTarget.LIB) },
                                        onBookClick = { vm.openSheet(ActiveSheet.BookDetail(it)) }
                                    )
                                    AppTab.CHAT -> ChatScreen(
                                        state = state,
                                        chatState = chatState,
                                        onGoSettings = { vm.selectTab(AppTab.SETTINGS) },
                                        onAcceptConsent = { vm.acceptChatConsent() },
                                        onRetry = { vm.retryChat() },
                                        onSetNick = { vm.setChatNick(it) },
                                        onSendMessage = { txt, clear -> vm.sendChatMessage(txt, clear) },
                                        onReportMessage = { vm.reportChatMessage(it) }
                                    )
                                    AppTab.SETTINGS -> SettingsScreen(
                                        state = state,
                                        ui = ui,
                                        onOpenConnectionGuide = { vm.openConnectionGuide() },
                                        onOpenLogin = { vm.openLogin(it) },
                                        onSyncNow = { vm.startSingleSync(it) },
                                        onLogoutClick = { vm.onLogoutClick(it) },
                                        onSetAutoSync = { src, en -> vm.setAutoSync(src, en) },
                                        onToggleCredCapture = { src, en -> vm.toggleCredentialCapture(src, en) },
                                        onForgetChat = { vm.forgetChat() },
                                        onSetTheme = { vm.setThemeMode(it) },
                                        onTogglePlace = { id, en -> vm.togglePlace(id, en) },
                                        onUpdateMealTime = { m, s, e -> vm.updateMealTime(m, s, e) },
                                        onAddPersonal = {
                                            vm.openSheet(
                                                ActiveSheet.AddPersonal(
                                                    day = PersianCalendar.todayIdx(),
                                                    startMin = 10 * 60,
                                                    endMin = 11 * 60 + 30,
                                                    isClass = false
                                                )
                                            )
                                        },
                                        onDeletePersonal = { vm.deletePersonalEvent(it) },
                                        onAnalyze = { vm.startAnalyze(it) },
                                        onToggleLog = { vm.toggleLog() }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (ui.showConnectionGuide) {
                BackHandler(enabled = ui.loginTarget == null) {
                    vm.closeConnectionGuide()
                }
                ConnectionGuideOverlay(
                    state = state,
                    ui = ui,
                    onStartPortal = { target -> vm.openLogin(target, fromGuide = true) },
                    onFinishOrSkip = { vm.closeConnectionGuide() }
                )
            }

            ui.loginTarget?.let { target ->
                PortalLoginDialog(
                    target = target,
                    armedCaptureSource = ui.armedCaptureSource,
                    hasSavedSiblingSso = !state.credUser["food"].isNullOrBlank() || !state.credUser["lms"].isNullOrBlank(),
                    onCredentialsCaptured = { src, u, p, cap ->
                        vm.onCredentialsCaptured(src, u, p, cap)
                    },
                    onDismiss = { startSync -> vm.closeLogin(startSync) }
                )
            }

            ActiveSheetHost(
                sheet = ui.activeSheet,
                state = state,
                noteError = ui.noteError,
                onDismiss = { vm.closeSheet() },
                onOpenSheet = { vm.openSheet(it) },
                onDeletePersonal = { vm.deletePersonalEvent(it) },
                onAddPersonal = { t, d, s, e, c -> vm.addPersonalEvent(t, d, s, e, c) },
                onAdjustBookRenew = { id, delta -> vm.adjustBookRenew(id, delta) },
                onSaveNoteText = { k, t, txt -> vm.saveNoteText(k, t, txt) },
                onScheduleReminder = { k, t, txt, at -> vm.scheduleReminder(k, t, txt, at) },
                onCancelReminder = { k -> vm.cancelReminder(k) }
            )

            PortalSyncWebViewHost(
                activeTask = activeSyncTask,
                onExecuteTask = { wv, task -> vm.executeActiveTask(wv, task) }
            )
        }
    }
}

@Composable
private fun TabIcon(tab: AppTab, selected: Boolean) {
    val icon = when (tab) {
        AppTab.WEEK -> if (selected) Icons.Filled.CalendarMonth else Icons.Outlined.CalendarMonth
        AppTab.DAY -> if (selected) Icons.Filled.ViewAgenda else Icons.Outlined.ViewAgenda
        AppTab.LMS -> if (selected) Icons.Filled.School else Icons.Outlined.School
        AppTab.BOOKS -> if (selected) Icons.Filled.Book else Icons.Outlined.Book
        AppTab.CHAT -> if (selected) Icons.Filled.ChatBubble else Icons.Outlined.ChatBubbleOutline
        AppTab.SETTINGS -> if (selected) Icons.Filled.Settings else Icons.Outlined.Settings
    }
    Icon(imageVector = icon, contentDescription = tab.label)
}
