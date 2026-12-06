package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.domain.AppState
import com.example.domain.EventType
import com.example.domain.LmsItem
import com.example.domain.PersianCalendar
import com.example.domain.ScheduleEngine
import com.example.ui.UiControlState
import com.example.ui.components.SyncStatusStrip
import com.example.ui.components.eventColorsFor
import com.example.ui.theme.LocalAutColors

@Composable
fun LmsScreen(
    state: AppState,
    ui: UiControlState,
    onLmsLogin: () -> Unit,
    onLmsClick: (String) -> Unit,
    onTogglePast: () -> Unit,
    onAddClass: () -> Unit,
    onDeletePersonal: (Long) -> Unit
) {
    val colors = LocalAutColors.current
    val classes = state.personal.filter { it.kind == "class" }
        .sortedWith(compareBy({ it.day }, { it.start }))

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!state.lms.connected) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colors.surface,
                border = BorderStroke(1.dp, colors.line),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("درس‌ها و مهلت‌ها", style = MaterialTheme.typography.titleMedium, color = colors.ink)
                    Text(
                        "با وارد شدن به سامانهٔ درس‌ها، اپ مهلت تمرین‌ها، بازهٔ کوئیزها و تاریخ امتحان‌ها را با ساعت دقیق می‌خواند و در برنامهٔ هفتگی نشان می‌دهد. اپ فقط می‌خواند و چیزی تحویل نمی‌دهد.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.muted
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = colors.surfaceElevated,
                        border = BorderStroke(1.dp, colors.lineSoft),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("مراحل اتصال (بسیار ساده):", style = MaterialTheme.typography.labelLarge, color = colors.accent)
                            Text("۱. دکمه «ورود به سامانهٔ درس‌ها» را بزنید (فیلترشکن خاموش باشد).", style = MaterialTheme.typography.bodySmall, color = colors.ink)
                            Text("۲. در صفحه کورسز چیزی تایپ نکنید؛ دکمه «ورود با سامانه یکپارچه» را بزنید.", style = MaterialTheme.typography.bodySmall, color = colors.ink)
                            Text("۳. پس از ورود، برنامه خودش درس‌ها و مهلت‌ها را می‌خواند و برمی‌گردد.", style = MaterialTheme.typography.bodySmall, color = colors.ink)
                        }
                    }
                    Button(
                        onClick = onLmsLogin,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("lms_login_button"),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.accentInk)
                    ) {
                        Text("ورود به سامانهٔ درس‌ها", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    }
                    if (ui.lmsNote.isNotBlank()) {
                        Text(ui.lmsNote, style = MaterialTheme.typography.bodySmall, color = colors.muted)
                    }
                }
            }
        } else {
            SyncStatusStrip(
                lastSync = state.lms.lastSync,
                busy = ui.lmsBusy,
                needLogin = ui.lmsNeedLogin,
                progressText = ui.lmsProgress,
                noteText = ui.lmsNote,
                onRelogin = onLmsLogin
            )

            // Legend
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                listOf(EventType.ASG, EventType.QUIZ, EventType.EXAM).forEach { type ->
                    val evColors = eventColorsFor(type)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(evColors.fg)
                        )
                        Text(type.label, style = MaterialTheme.typography.labelMedium, color = colors.muted)
                    }
                }
            }

            val now = System.currentTimeMillis()
            val sortedAll = state.lms.items.sortedBy { it.start }
            val upcoming = sortedAll.filter { (if (it.point) it.start else it.end) >= now }
            val past = sortedAll.filter { (if (it.point) it.start else it.end) < now }.reversed()

            if (upcoming.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.line),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "مهلت یا کوئیز پیش‌رویی پیدا نشد.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.muted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(24.dp)
                    )
                }
            } else {
                upcoming.forEach { it ->
                    LmsCard(item = it, now = now, onClick = { onLmsClick(it.id) })
                }
            }

            if (past.isNotEmpty()) {
                OutlinedButton(
                    onClick = onTogglePast,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("lms_toggle_past"),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, colors.line)
                ) {
                    Text(
                        text = if (ui.showPastLms) "پنهان کردن گذشته‌ها" else "نمایش گذشته‌ها (${PersianCalendar.faDigits(past.size)})",
                        color = colors.ink
                    )
                }
                if (ui.showPastLms) {
                    past.forEach { it ->
                        LmsCard(item = it, now = now, onClick = { onLmsClick(it.id) })
                    }
                }
            }
        }

        // Fixed weekly class schedule card
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = colors.surface,
            border = BorderStroke(1.dp, colors.line),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("برنامهٔ ثابت کلاس‌ها", style = MaterialTheme.typography.titleMedium, color = colors.ink)
                if (classes.isEmpty()) {
                    Text(
                        "سامانهٔ درس‌ها ساعت کلاس را نمی‌دهد. روز و ساعت هر کلاس را یک بار اضافه کنید تا هر هفته در برنامه بیاید.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.muted
                    )
                } else {
                    classes.forEach { cls ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = colors.cls.bg,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${cls.title} · ${PersianCalendar.DAYS[cls.day]} ${PersianCalendar.fmtMin(cls.start)}–${PersianCalendar.fmtMin(cls.end)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.cls.fg,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = { onDeletePersonal(cls.id) }) {
                                    Text("حذف", color = colors.cls.fg, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
                OutlinedButton(
                    onClick = onAddClass,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("add_class_button"),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, colors.line)
                ) {
                    Text("افزودن کلاس", color = colors.ink)
                }
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun LmsCard(
    item: LmsItem,
    now: Long,
    onClick: () -> Unit
) {
    val colors = LocalAutColors.current
    val type = ScheduleEngine.lmsType(item)
    val evColors = eventColorsFor(type)
    val live = !item.point && item.start <= now && item.end >= now
    val pillText = if (live) "در حال برگزاری" else ScheduleEngine.lmsLeft(if (item.point) item.start else item.end, now)

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.line),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag("lms_card_${item.id}")
    ) {
        Column(
            modifier = Modifier
                .drawBehind {
                    drawLine(
                        color = evColors.fg,
                        start = Offset(size.width - 2.5.dp.toPx(), 0f),
                        end = Offset(size.width - 2.5.dp.toPx(), size.height),
                        strokeWidth = 5.dp.toPx()
                    )
                }
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(item.title, style = MaterialTheme.typography.titleMedium, color = colors.ink)
            Text(item.course.ifBlank { "—" }, style = MaterialTheme.typography.bodySmall, color = colors.muted)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = ScheduleEngine.lmsWhen(item),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.ink,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(evColors.bg)
                        .padding(horizontal = 9.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = pillText,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = evColors.fg
                    )
                }
            }
            Text(
                text = type.label + if (item.actionName.isNotBlank()) " · ${item.actionName}" else "",
                style = MaterialTheme.typography.bodySmall,
                color = colors.muted
            )
        }
    }
}
