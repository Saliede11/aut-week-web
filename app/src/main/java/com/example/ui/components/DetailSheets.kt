package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.data.SyncTarget
import com.example.domain.AppState
import com.example.domain.EventType
import com.example.domain.ONLINE_MAX_RENEW
import com.example.domain.PersianCalendar
import com.example.domain.ScheduleEngine
import com.example.domain.ScheduleEvent
import com.example.ui.ActiveSheet
import com.example.ui.UiControlState
import com.example.ui.theme.LocalAutColors
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

private data class PortalGuideSpec(
    val stepNum: Int,
    val target: SyncTarget,
    val shortTitle: String,
    val subtitle: String,
    val steps: List<String>,
    val ctaLabel: String,
    val reconnectLabel: String
)

@Composable
fun ConnectionGuideOverlay(
    state: AppState,
    ui: UiControlState,
    onStartPortal: (SyncTarget) -> Unit,
    onFinishOrSkip: () -> Unit
) {
    val colors = LocalAutColors.current
    val portals = remember {
        listOf(
            PortalGuideSpec(
                stepNum = 1,
                target = SyncTarget.FOOD,
                shortTitle = "سلف و رزرو غذا",
                subtitle = "خواندن برنامه وعده‌های غذایی، استخر و باشگاه",
                steps = listOf(
                    "دکمه «اتصال به سلف» را بزنید تا صفحه ورود باز شود.",
                    "شماره دانشجویی و رمز سامانه یکپارچه را وارد کنید و دکمه ورود را بزنید.",
                    "چند ثانیه صبر کنید تا جدول غذا دیده شود؛ برنامه خودش ورود را تشخیص می‌دهد و برمی‌گردد."
                ),
                ctaLabel = "اتصال گام ۱: سلف و رزرو غذا",
                reconnectLabel = "ورود دوباره به سلف"
            ),
            PortalGuideSpec(
                stepNum = 2,
                target = SyncTarget.LMS,
                shortTitle = "سامانه درس‌ها (کورسز)",
                subtitle = "خواندن مهلت تمرین‌ها، کوئیزها و تاریخ امتحان‌ها",
                steps = listOf(
                    "دکمه «اتصال به درس‌ها» را بزنید.",
                    "در صفحه اول کورسز چیزی ننویسید؛ فقط دکمه «ورود با سامانه یکپارچه» (یا دکمه کمکی بالای صفحه) را بزنید.",
                    "اگر صفحه رمز خواست، شماره دانشجویی و رمز یکپارچه را بزنید تا به محض باز شدن درس‌ها خودکار برگردد."
                ),
                ctaLabel = "اتصال گام ۲: سامانه درس‌ها",
                reconnectLabel = "ورود دوباره به درس‌ها"
            ),
            PortalGuideSpec(
                stepNum = 3,
                target = SyncTarget.LIB,
                shortTitle = "کتابخانه دیجیتال",
                subtitle = "خواندن کتاب‌های امانتی و هشدار مهلت بازگشت",
                steps = listOf(
                    "دکمه «اتصال به کتابخانه» را بزنید و در صفحه بازشده گزینه «ورود به سیستم» را انتخاب کنید.",
                    "نام کاربری، رمز کتابخانه و کد امنیتی داخل عکس را با دقت وارد کنید.",
                    "پس از ورود موفق به صفحه کاربری، برنامه خودکار کتاب‌های امانتی شما را می‌خواند."
                ),
                ctaLabel = "اتصال گام ۳: کتابخانه",
                reconnectLabel = "ورود دوباره به کتابخانه"
            )
        )
    }

    val connectedMap = mapOf(
        SyncTarget.FOOD to state.connected,
        SyncTarget.LMS to state.lms.connected,
        SyncTarget.LIB to state.lib.connected
    )
    val connectedCount = connectedMap.values.count { it }
    val nextSpec = portals.firstOrNull { connectedMap[it.target] != true }

    var expandedTarget by remember(nextSpec?.target) {
        mutableStateOf<SyncTarget?>(nextSpec?.target ?: SyncTarget.FOOD)
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = colors.bg
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "راه‌اندازی سریع و راهنمای اتصال",
                            style = MaterialTheme.typography.headlineSmall,
                            color = colors.ink
                        )
                        Text(
                            text = "برنامه فقط می‌خواند؛ هیچ تغییری در رزرو یا درس‌های شما نمی‌دهد.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.muted
                        )
                    }
                    IconButton(
                        onClick = onFinishOrSkip,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("guide_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "بستن راهنما",
                            tint = colors.ink
                        )
                    }
                }

                // Overall progress strip
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.line),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "وضعیت اتصال سامانه‌ها",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.ink
                            )
                            Text(
                                text = "${PersianCalendar.faDigits(connectedCount)} از ۳ متصل",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (connectedCount == 3) colors.ok else colors.accent
                            )
                        }
                        LinearProgressIndicator(
                            progress = { connectedCount / 3f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape),
                            color = if (connectedCount == 3) colors.ok else colors.accent,
                            trackColor = colors.lineSoft
                        )
                    }
                }

                // Celebration banner when a step just succeeded
                ui.lastConnectedHighlight?.let { doneTarget ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = colors.me.bg,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = "اتصال موفق",
                                tint = colors.ok
                            )
                            Text(
                                text = "${doneTarget.label} با موفقیت وصل شد و اطلاعات خوانده شد!" +
                                    if (nextSpec != null) " آماده برای گام ${PersianCalendar.faDigits(nextSpec.stepNum)}." else "",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.ok
                            )
                        }
                    }
                }

                // Essential tips before starting
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.today,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "قبل از شروع به این ۳ نکته دقت کنید:",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.ink
                        )
                        listOf(
                            "۱. حتماً فیلترشکن (VPN) را خاموش کنید تا سایت‌های دانشگاه باز شوند.",
                            "۲. رمز شما فقط داخل گوشی خودتان می‌ماند و جای دیگری فرستاده نمی‌شود.",
                            "۳. اگر اول گام ۱ (سلف) را وصل کنید، گام ۲ (کورسز) خیلی سریع‌تر وصل می‌شود."
                        ).forEach { tip ->
                            Text(
                                text = tip,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.ink
                            )
                        }
                    }
                }

                // 3 Step-by-Step Portal Cards
                portals.forEach { spec ->
                    val isConnected = connectedMap[spec.target] == true
                    val isBusy = when (spec.target) {
                        SyncTarget.FOOD -> ui.foodBusy
                        SyncTarget.LMS -> ui.lmsBusy
                        SyncTarget.LIB -> ui.libBusy
                    }
                    val busyProgress = when (spec.target) {
                        SyncTarget.FOOD -> ui.foodProgress
                        SyncTarget.LMS -> ui.lmsProgress
                        SyncTarget.LIB -> ui.libProgress
                    }
                    val errorNote = when (spec.target) {
                        SyncTarget.FOOD -> ui.foodNote
                        SyncTarget.LMS -> ui.lmsNote
                        SyncTarget.LIB -> ui.libNote
                    }
                    val isExpanded = expandedTarget == spec.target

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = colors.surface,
                        border = BorderStroke(
                            width = if (isExpanded) 1.5.dp else 1.dp,
                            color = when {
                                isConnected -> colors.ok.copy(alpha = 0.45f)
                                isExpanded -> colors.accent
                                else -> colors.line
                            }
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        expandedTarget = if (isExpanded) null else spec.target
                                    }
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(if (isConnected) colors.me.bg else colors.today),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isConnected) {
                                        Icon(
                                            imageVector = Icons.Filled.CheckCircle,
                                            contentDescription = "متصل",
                                            tint = colors.ok,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    } else {
                                        Text(
                                            text = PersianCalendar.faDigits(spec.stepNum),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = colors.accent
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "گام ${PersianCalendar.faDigits(spec.stepNum)}: ${spec.shortTitle}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = colors.ink
                                    )
                                    Text(
                                        text = spec.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.muted
                                    )
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = if (isConnected) colors.me.bg else colors.lineSoft
                                ) {
                                    Text(
                                        text = when {
                                            isBusy -> "در حال اتصال…"
                                            isConnected -> "متصل"
                                            else -> "آماده"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isConnected) colors.ok else colors.muted,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                Icon(
                                    imageVector = if (isExpanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                                    contentDescription = if (isExpanded) "بستن مراحل" else "نمایش مراحل",
                                    tint = colors.muted
                                )
                            }

                            AnimatedVisibility(visible = isExpanded) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    spec.steps.forEachIndexed { idx, stepLine ->
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(22.dp)
                                                    .clip(CircleShape)
                                                    .background(colors.lineSoft),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = PersianCalendar.faDigits(idx + 1),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = colors.ink
                                                )
                                            }
                                            Text(
                                                text = stepLine,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colors.ink,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }

                                    if (errorNote.isNotBlank() && !isBusy) {
                                        Text(
                                            text = errorNote,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.danger
                                        )
                                    }

                                    if (isConnected) {
                                        OutlinedButton(
                                            onClick = { onStartPortal(spec.target) },
                                            enabled = !isBusy,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .testTag("guide_portal_button_${spec.target.name.lowercase()}"),
                                            shape = RoundedCornerShape(10.dp),
                                            border = BorderStroke(1.dp, colors.line)
                                        ) {
                                            Text(
                                                text = if (isBusy) busyProgress.ifBlank { "در حال خواندن…" } else spec.reconnectLabel,
                                                color = colors.ink
                                            )
                                        }
                                    } else {
                                        Button(
                                            onClick = { onStartPortal(spec.target) },
                                            enabled = !isBusy,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .testTag("guide_portal_button_${spec.target.name.lowercase()}"),
                                            shape = RoundedCornerShape(10.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = colors.accent,
                                                contentColor = colors.accentInk
                                            )
                                        ) {
                                            Text(
                                                text = if (isBusy) busyProgress.ifBlank { "در حال اتصال…" } else spec.ctaLabel,
                                                style = MaterialTheme.typography.labelLarge
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))

                // Primary Next-Step / Enter App Action
                if (nextSpec != null) {
                    val nextBusy = when (nextSpec.target) {
                        SyncTarget.FOOD -> ui.foodBusy
                        SyncTarget.LMS -> ui.lmsBusy
                        SyncTarget.LIB -> ui.libBusy
                    }
                    Button(
                        onClick = { onStartPortal(nextSpec.target) },
                        enabled = !nextBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("onboarding_login_button"),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.accent,
                            contentColor = colors.accentInk
                        )
                    ) {
                        Text(
                            text = if (connectedCount == 0) {
                                "شروع اتصال گام‌به‌گام (از گام ۱: سلف)"
                            } else {
                                "ادامه به گام ${PersianCalendar.faDigits(nextSpec.stepNum)}: ${nextSpec.shortTitle}"
                            },
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                    TextButton(
                        onClick = onFinishOrSkip,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("onboarding_skip_button")
                    ) {
                        Text(
                            text = if (connectedCount > 0) "ورود به برنامه (اتصال بقیه بعداً)" else "ادامه با برنامه شخصی (اتصال بعداً)",
                            color = colors.muted
                        )
                    }
                } else {
                    Button(
                        onClick = onFinishOrSkip,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("guide_enter_app_button"),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.ok,
                            contentColor = colors.accentInk
                        )
                    ) {
                        Text("همه سامانه‌ها متصل شدند · ورود به برنامه", style = MaterialTheme.typography.labelLarge)
                    }
                }

                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActiveSheetHost(
    sheet: ActiveSheet?,
    state: AppState,
    noteError: String,
    onDismiss: () -> Unit,
    onOpenSheet: (ActiveSheet) -> Unit,
    onDeletePersonal: (Long) -> Unit,
    onAddPersonal: (title: String, day: Int, start: Int, end: Int, isClass: Boolean) -> Unit,
    onAdjustBookRenew: (bookId: String, delta: Int) -> Unit,
    onSaveNoteText: (key: String, title: String, text: String) -> Unit,
    onScheduleReminder: (key: String, title: String, noteText: String, atMillis: Long) -> Unit,
    onCancelReminder: (key: String) -> Unit
) {
    if (sheet == null) return
    val colors = LocalAutColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        contentColor = colors.ink
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (sheet) {
                is ActiveSheet.EventDetail -> EventDetailContent(
                    ev = sheet.event,
                    state = state,
                    noteError = noteError,
                    onDeletePersonal = onDeletePersonal,
                    onSaveNoteText = onSaveNoteText,
                    onScheduleReminder = onScheduleReminder,
                    onCancelReminder = onCancelReminder,
                    onClose = onDismiss
                )

                is ActiveSheet.LmsDetail -> LmsDetailContent(
                    lmsId = sheet.lmsId,
                    state = state,
                    noteError = noteError,
                    onSaveNoteText = onSaveNoteText,
                    onScheduleReminder = onScheduleReminder,
                    onCancelReminder = onCancelReminder,
                    onClose = onDismiss
                )

                is ActiveSheet.BookDetail -> BookDetailContent(
                    bookId = sheet.bookId,
                    state = state,
                    onAdjustRenew = onAdjustBookRenew,
                    onClose = onDismiss
                )

                is ActiveSheet.DayDeadlines -> DayDeadlinesContent(
                    day = sheet.day,
                    state = state,
                    onBookClick = { onOpenSheet(ActiveSheet.BookDetail(it)) },
                    onLmsClick = { onOpenSheet(ActiveSheet.LmsDetail(it)) },
                    onClose = onDismiss
                )

                is ActiveSheet.AddPersonal -> AddPersonalContent(
                    initial = sheet,
                    courseSuggestions = ScheduleEngine.courseNames(state),
                    onSubmit = onAddPersonal,
                    onClose = onDismiss
                )
            }
        }
    }
}

@Composable
private fun EventDetailContent(
    ev: ScheduleEvent,
    state: AppState,
    noteError: String,
    onDeletePersonal: (Long) -> Unit,
    onSaveNoteText: (String, String, String) -> Unit,
    onScheduleReminder: (String, String, String, Long) -> Unit,
    onCancelReminder: (String) -> Unit,
    onClose: () -> Unit
) {
    val colors = LocalAutColors.current
    val today = LocalDate.now()
    Text(ev.title, style = MaterialTheme.typography.titleLarge, color = colors.ink)

    val rows = buildList {
        add("نوع" to (ev.type.label + if (ev.sub.isNotBlank()) " · ${ev.sub}" else ""))
        if (ev.food.isNotBlank()) add("غذا" to ev.food)
        add("روز" to PersianCalendar.DAYS[ev.day])
        add("ساعت" to "${PersianCalendar.fmtMin(ev.start)} تا ${PersianCalendar.fmtMin(ev.end)}")
        if (ev.status.isNotBlank()) add("وضعیت" to ev.status)
        if (ev.tip.isNotBlank() && ev.tip != ev.status) add("توضیح سایت" to ev.tip)
    }

    if (ev.type == EventType.FOOD) {
        DetailTable(rows)
    } else {
        val key = ScheduleEngine.eventKey(ev, state.week, today)
        val ms = ScheduleEngine.eventStartMs(ev, state.week, today)
        DetailTable(rows)
        NoteAndReminderBox(
            noteKey = key,
            eventTitle = ev.title,
            eventMs = ms,
            state = state,
            noteError = noteError,
            onSaveNoteText = onSaveNoteText,
            onScheduleReminder = onScheduleReminder,
            onCancelReminder = onCancelReminder
        )
    }

    ev.personalId?.let { pid ->
        OutlinedButton(
            onClick = { onDeletePersonal(pid) },
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("sheet_delete_personal"),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, colors.line)
        ) {
            Text("حذف از برنامه شخصی", color = colors.danger)
        }
    }
    CloseButton(onClose)
}

@Composable
private fun LmsDetailContent(
    lmsId: String,
    state: AppState,
    noteError: String,
    onSaveNoteText: (String, String, String) -> Unit,
    onScheduleReminder: (String, String, String, Long) -> Unit,
    onCancelReminder: (String) -> Unit,
    onClose: () -> Unit
) {
    val colors = LocalAutColors.current
    val item = state.lms.items.firstOrNull { it.id == lmsId }
    if (item == null) {
        Text("مورد پیدا نشد.", color = colors.muted)
        CloseButton(onClose)
        return
    }
    val type = ScheduleEngine.lmsType(item)
    val evColors = eventColorsFor(type)
    Text(item.title, style = MaterialTheme.typography.titleLarge, color = colors.ink)

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("نوع:", style = MaterialTheme.typography.bodySmall, color = colors.muted)
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(evColors.bg)
                .padding(horizontal = 10.dp, vertical = 2.dp)
        ) {
            Text(type.label, style = MaterialTheme.typography.labelMedium, color = evColors.fg)
        }
    }

    val rows = buildList {
        if (item.course.isNotBlank()) add("درس" to item.course)
        if (item.point) {
            val lbl = when (item.only) {
                "open" -> "شروع"
                "close" -> "پایان"
                else -> "مهلت"
            }
            add(lbl to PersianCalendar.pfTime(item.start))
        } else {
            add("شروع" to PersianCalendar.pfTime(item.start))
            add("پایان" to PersianCalendar.pfTime(item.end))
        }
        add("باقی‌مانده" to ScheduleEngine.lmsLeft(if (item.point) item.start else item.end))
        if (item.actionName.isNotBlank()) add("وضعیت سایت" to item.actionName)
    }
    DetailTable(rows)

    NoteAndReminderBox(
        noteKey = "lms|${item.id}",
        eventTitle = item.title,
        eventMs = item.start,
        state = state,
        noteError = noteError,
        onSaveNoteText = onSaveNoteText,
        onScheduleReminder = onScheduleReminder,
        onCancelReminder = onCancelReminder
    )

    Text(
        "ساعت ۰۰:۰۰ یعنی اول همان روز؛ در برنامهٔ هفتگی پایان روز قبل نشان داده می‌شود.",
        style = MaterialTheme.typography.bodySmall,
        color = colors.muted
    )
    CloseButton(onClose)
}

@Composable
private fun BookDetailContent(
    bookId: String,
    state: AppState,
    onAdjustRenew: (String, Int) -> Unit,
    onClose: () -> Unit
) {
    val colors = LocalAutColors.current
    val book = state.lib.books.firstOrNull { it.id == bookId }
    if (book == null) {
        Text("کتاب پیدا نشد.", color = colors.muted)
        CloseButton(onClose)
        return
    }
    val info = ScheduleEngine.bookInfo(book, state.lib)
    val bColors = bookColorsFor(info.kind)
    val dueDisplay = info.gregorianDue?.let { PersianCalendar.pfFullDate(it) } ?: book.due

    Text(book.title, style = MaterialTheme.typography.titleLarge, color = colors.ink)
    val rows = buildList {
        add("دانشکده / محل" to book.loc.ifBlank { "—" })
        add("مهلت بازگشت" to dueDisplay)
        add("باقی‌مانده" to ScheduleEngine.leftText(info.daysLeft))
        if (book.loan.isNotBlank()) {
            add("تاریخ امانت" to PersianCalendar.faDigits(book.loan) + if (book.days != null) " · ${PersianCalendar.faDigits(book.days)} روز" else "")
        }
        if (book.barcode.isNotBlank()) add("بارکد" to book.barcode)
        if (book.resv > 0) add("رزرو دیگران" to PersianCalendar.faDigits(book.resv))
    }
    DetailTable(rows)

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("وضعیت:", style = MaterialTheme.typography.bodySmall, color = colors.muted)
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(bColors.bg)
                .padding(horizontal = 10.dp, vertical = 2.dp)
        ) {
            Text(info.kind.label, style = MaterialTheme.typography.labelMedium, color = bColors.fg)
        }
    }

    Text("تمدید آنلاین انجام‌شده", style = MaterialTheme.typography.titleMedium, color = colors.ink)
    if (book.rc != null) {
        Text(
            "${PersianCalendar.faDigits(info.renewCount)} از ${PersianCalendar.faDigits(ONLINE_MAX_RENEW)}",
            style = MaterialTheme.typography.titleMedium,
            color = colors.ink
        )
        Text("این عدد از خود سایت خوانده شده است.", style = MaterialTheme.typography.bodySmall, color = colors.muted)
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = { onAdjustRenew(book.id, -1) },
                modifier = Modifier.size(48.dp),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, colors.line)
            ) {
                Text("−", style = MaterialTheme.typography.titleLarge, color = colors.ink)
            }
            Text(
                "${PersianCalendar.faDigits(info.renewCount)} از ${PersianCalendar.faDigits(ONLINE_MAX_RENEW)}",
                style = MaterialTheme.typography.titleMedium,
                color = colors.ink
            )
            OutlinedButton(
                onClick = { onAdjustRenew(book.id, 1) },
                modifier = Modifier.size(48.dp),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, colors.line)
            ) {
                Text("+", style = MaterialTheme.typography.titleLarge, color = colors.ink)
            }
        }
        Text(
            "${PersianCalendar.faDigits(ONLINE_MAX_RENEW)} بار تمدید آنلاین مجاز است و بار بعد باید حضوری باشد. اگر مهلت یک کتاب در سایت بیشتر شود، اپ خودش یک تمدید ثبت می‌کند؛ اگر نه، با این دکمه‌ها اصلاح کنید.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.muted
        )
    }
    CloseButton(onClose)
}

@Composable
private fun DayDeadlinesContent(
    day: Int,
    state: AppState,
    onBookClick: (String) -> Unit,
    onLmsClick: (String) -> Unit,
    onClose: () -> Unit
) {
    val colors = LocalAutColors.current
    val today = LocalDate.now()
    val books = ScheduleEngine.deadlines(state, today)[day]
    val wins = ScheduleEngine.lmsWeek(state, today).allday[day]
    Text("مهلت‌ها و بازه‌ها · ${PersianCalendar.DAYS[day]}", style = MaterialTheme.typography.titleLarge, color = colors.ink)

    books.forEach { entry ->
        val bColors = bookColorsFor(entry.info.kind)
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = bColors.bg,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable { onBookClick(entry.book.id) }
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text(entry.book.title, style = MaterialTheme.typography.titleMedium, color = bColors.fg)
                Text("${entry.book.loc} · ${entry.info.kind.label}", style = MaterialTheme.typography.bodySmall, color = bColors.fg.copy(alpha = 0.9f))
            }
        }
    }
    wins.forEach { it ->
        val t = ScheduleEngine.lmsType(it)
        val evColors = eventColorsFor(t)
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = evColors.bg,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable { onLmsClick(it.id) }
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text(it.title, style = MaterialTheme.typography.titleMedium, color = evColors.fg)
                if (it.course.isNotBlank()) {
                    Text(it.course, style = MaterialTheme.typography.bodySmall, color = evColors.fg.copy(alpha = 0.9f))
                }
            }
        }
    }
    CloseButton(onClose)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddPersonalContent(
    initial: ActiveSheet.AddPersonal,
    courseSuggestions: List<String>,
    onSubmit: (title: String, day: Int, start: Int, end: Int, isClass: Boolean) -> Unit,
    onClose: () -> Unit
) {
    val colors = LocalAutColors.current
    var title by remember { mutableStateOf("") }
    var day by remember { mutableIntStateOf(initial.day.coerceIn(0, 6)) }
    var startMin by remember { mutableIntStateOf(initial.startMin) }
    var endMin by remember { mutableIntStateOf(initial.endMin) }
    var errorMsg by remember { mutableStateOf("") }
    var dayMenuExpanded by remember { mutableStateOf(false) }
    var suggestionsExpanded by remember { mutableStateOf(false) }
    var pickingStart by remember { mutableStateOf<Boolean?>(null) }

    pickingStart?.let { isStart ->
        val initM = if (isStart) startMin else endMin
        val tpState = rememberTimePickerState(
            initialHour = (initM / 60).coerceIn(0, 23),
            initialMinute = (initM % 60).coerceIn(0, 59),
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { pickingStart = null },
            title = { Text(if (isStart) "ساعت شروع" else "ساعت پایان") },
            text = {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    TimePicker(state = tpState)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val m = tpState.hour * 60 + tpState.minute
                    if (isStart) startMin = m else endMin = m
                    pickingStart = null
                }) { Text("تأیید") }
            },
            dismissButton = {
                TextButton(onClick = { pickingStart = null }) { Text("انصراف") }
            }
        )
    }

    Text(
        text = if (initial.isClass) "کلاس جدید" else "برنامه شخصی جدید",
        style = MaterialTheme.typography.titleLarge,
        color = colors.ink
    )

    Box(modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = title,
            onValueChange = {
                title = it
                if (initial.isClass && courseSuggestions.isNotEmpty()) {
                    suggestionsExpanded = it.isNotBlank()
                }
            },
            label = { Text(if (initial.isClass) "نام درس" else "عنوان") },
            placeholder = { Text(if (initial.isClass) "مثلاً اصول ترموهیدرولیک" else "مثلاً مطالعه") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("add_personal_title")
        )
        if (initial.isClass && courseSuggestions.isNotEmpty()) {
            val filtered = courseSuggestions.filter { it.contains(title, ignoreCase = true) }
            DropdownMenu(
                expanded = suggestionsExpanded && filtered.isNotEmpty(),
                onDismissRequest = { suggestionsExpanded = false }
            ) {
                filtered.take(6).forEach { crs ->
                    DropdownMenuItem(
                        text = { Text(crs) },
                        onClick = {
                            title = crs
                            suggestionsExpanded = false
                        }
                    )
                }
            }
        }
    }

    if (initial.isClass && courseSuggestions.isNotEmpty()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            courseSuggestions.take(3).forEach { crs ->
                Surface(
                    shape = CircleShape,
                    color = colors.lineSoft,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { title = crs }
                ) {
                    Text(
                        text = crs,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.ink,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(
            onClick = { dayMenuExpanded = true },
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("add_personal_day"),
            shape = RoundedCornerShape(9.dp),
            border = BorderStroke(1.dp, colors.line)
        ) {
            Text("روز: ${PersianCalendar.DAYS[day]}", color = colors.ink)
        }
        DropdownMenu(
            expanded = dayMenuExpanded,
            onDismissRequest = { dayMenuExpanded = false }
        ) {
            PersianCalendar.DAYS.forEachIndexed { idx, name ->
                DropdownMenuItem(
                    text = { Text(name) },
                    onClick = {
                        day = idx
                        dayMenuExpanded = false
                    }
                )
            }
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OutlinedButton(
            onClick = { pickingStart = true },
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("add_personal_start"),
            shape = RoundedCornerShape(9.dp),
            border = BorderStroke(1.dp, colors.line)
        ) {
            Text("شروع: ${PersianCalendar.fmtMin(startMin)}", color = colors.ink)
        }
        OutlinedButton(
            onClick = { pickingStart = false },
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("add_personal_end"),
            shape = RoundedCornerShape(9.dp),
            border = BorderStroke(1.dp, colors.line)
        ) {
            Text("پایان: ${PersianCalendar.fmtMin(endMin)}", color = colors.ink)
        }
    }

    if (errorMsg.isNotBlank()) {
        Text(errorMsg, style = MaterialTheme.typography.bodySmall, color = colors.danger)
    }

    Button(
        onClick = {
            when {
                title.isBlank() -> errorMsg = "عنوان را بنویسید."
                endMin <= startMin -> errorMsg = "ساعت پایان باید بعد از شروع باشد."
                else -> onSubmit(title, day, startMin, endMin, initial.isClass)
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag("add_personal_submit"),
        shape = RoundedCornerShape(10.dp),
        colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.accentInk)
    ) {
        Text("افزودن")
    }
    CloseButton(onClose)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NoteAndReminderBox(
    noteKey: String,
    eventTitle: String,
    eventMs: Long,
    state: AppState,
    noteError: String,
    onSaveNoteText: (String, String, String) -> Unit,
    onScheduleReminder: (String, String, String, Long) -> Unit,
    onCancelReminder: (String) -> Unit
) {
    val colors = LocalAutColors.current
    val existing = state.notes[noteKey]
    var text by remember(noteKey) { mutableStateOf(existing?.text ?: "") }
    var remOpen by remember(noteKey) { mutableStateOf(false) }
    var selectedOffsetMin by remember(noteKey) { mutableIntStateOf(30) }
    var customMode by remember(noteKey) { mutableStateOf(false) }
    var customDateMillis by remember(noteKey) { mutableStateOf(System.currentTimeMillis() + 3600_000L) }
    var showCustomDatePicker by remember { mutableStateOf(false) }
    var showCustomTimePicker by remember { mutableStateOf(false) }

    LaunchedEffect(text) {
        if (text != (existing?.text ?: "")) {
            delay(450)
            onSaveNoteText(noteKey, eventTitle, text)
        }
    }

    val rem = existing?.remind
    val activeRem = rem != null && rem.at > System.currentTimeMillis()

    if (showCustomDatePicker) {
        val dpState = rememberDatePickerState(initialSelectedDateMillis = customDateMillis)
        DatePickerDialog(
            onDismissRequest = { showCustomDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    dpState.selectedDateMillis?.let { pickedDate ->
                        val oldDt = Instant.ofEpochMilli(customDateMillis).atZone(ZoneId.systemDefault())
                        val newLocal = Instant.ofEpochMilli(pickedDate).atZone(ZoneId.systemDefault()).toLocalDate()
                        customDateMillis = newLocal.atTime(oldDt.hour, oldDt.minute).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    }
                    showCustomDatePicker = false
                    showCustomTimePicker = true
                }) { Text("بعدی") }
            },
            dismissButton = {
                TextButton(onClick = { showCustomDatePicker = false }) { Text("انصراف") }
            }
        ) {
            DatePicker(state = dpState)
        }
    }

    if (showCustomTimePicker) {
        val dt = Instant.ofEpochMilli(customDateMillis).atZone(ZoneId.systemDefault())
        val tpState = rememberTimePickerState(initialHour = dt.hour, initialMinute = dt.minute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { showCustomTimePicker = false },
            title = { Text("ساعت یادآوری") },
            text = {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    TimePicker(state = tpState)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val d = Instant.ofEpochMilli(customDateMillis).atZone(ZoneId.systemDefault()).toLocalDate()
                    customDateMillis = d.atTime(tpState.hour, tpState.minute).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    showCustomTimePicker = false
                }) { Text("تأیید") }
            },
            dismissButton = {
                TextButton(onClick = { showCustomTimePicker = false }) { Text("انصراف") }
            }
        )
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = colors.bg,
        border = BorderStroke(1.dp, colors.line),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("یادداشت", style = MaterialTheme.typography.titleSmall, color = colors.ink)
                IconButton(
                    onClick = {
                        onSaveNoteText(noteKey, eventTitle, text)
                        if (activeRem) {
                            onCancelReminder(noteKey)
                            remOpen = false
                        } else {
                            remOpen = !remOpen
                        }
                    },
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(if (activeRem) colors.accent else colors.surface)
                        .testTag("note_bell_button")
                ) {
                    Icon(
                        imageVector = if (activeRem) Icons.Filled.Notifications else Icons.Outlined.Notifications,
                        contentDescription = if (activeRem) "لغو یادآوری" else "تنظیم یادآوری",
                        tint = if (activeRem) colors.accentInk else colors.muted
                    )
                }
            }

            OutlinedTextField(
                value = text,
                onValueChange = { if (it.length <= 600) text = it },
                placeholder = { Text("یادداشت اختیاری برای این زمان…") },
                minLines = 3,
                maxLines = 5,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("note_text_input")
            )

            if (rem != null) {
                Text(
                    text = (if (rem.at < System.currentTimeMillis()) "یادآوری فرستاده شد: " else "یادآوری: ") + PersianCalendar.pfTime(rem.at),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.accent
                )
            }

            if (remOpen) {
                val options = listOf(
                    10 to "۱۰ دقیقه قبل",
                    30 to "۳۰ دقیقه قبل",
                    60 to "۱ ساعت قبل",
                    180 to "۳ ساعت قبل",
                    1440 to "۱ روز قبل",
                    -1 to "زمان دلخواه…"
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("یادآوری قبل از شروع", style = MaterialTheme.typography.labelMedium, color = colors.muted)
                    options.chunked(3).forEach { rowOpts ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            rowOpts.forEach { (mins, label) ->
                                val selected = if (mins == -1) customMode else (!customMode && selectedOffsetMin == mins)
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (selected) colors.accent else colors.surface,
                                    border = BorderStroke(1.dp, if (selected) colors.accent else colors.line),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            if (mins == -1) {
                                                customMode = true
                                                showCustomDatePicker = true
                                            } else {
                                                customMode = false
                                                selectedOffsetMin = mins
                                            }
                                        }
                                        .padding(vertical = 8.dp)
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) colors.accentInk else colors.ink,
                                        modifier = Modifier.padding(horizontal = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                    if (customMode) {
                        OutlinedButton(
                            onClick = { showCustomDatePicker = true },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(9.dp),
                            border = BorderStroke(1.dp, colors.line)
                        ) {
                            Text("زمان انتخاب‌شده: ${PersianCalendar.pfTime(customDateMillis)}", color = colors.ink)
                        }
                    }
                    Button(
                        onClick = {
                            onSaveNoteText(noteKey, eventTitle, text)
                            val targetMs = if (customMode) customDateMillis else (eventMs - selectedOffsetMin * 60_000L)
                            onScheduleReminder(noteKey, eventTitle, text, targetMs)
                            remOpen = false
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .testTag("note_set_reminder_button"),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.accentInk)
                    ) {
                        Text("تنظیم یادآوری")
                    }
                }
            }

            if (noteError.isNotBlank()) {
                Text(noteError, style = MaterialTheme.typography.bodySmall, color = colors.danger)
            }
        }
    }
}

@Composable
private fun DetailTable(rows: List<Pair<String, String>>) {
    val colors = LocalAutColors.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        rows.forEach { (k, v) ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(k, style = MaterialTheme.typography.bodySmall, color = colors.muted)
                Text(v, style = MaterialTheme.typography.bodyMedium, color = colors.ink, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun CloseButton(onClose: () -> Unit) {
    val colors = LocalAutColors.current
    OutlinedButton(
        onClick = onClose,
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag("sheet_close_button"),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, colors.line)
    ) {
        Text("بستن", color = colors.ink)
    }
}
