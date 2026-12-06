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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.example.domain.BookKind
import com.example.domain.ONLINE_MAX_RENEW
import com.example.domain.PersianCalendar
import com.example.domain.ScheduleEngine
import com.example.ui.UiControlState
import com.example.ui.components.SyncStatusStrip
import com.example.ui.components.bookColorsFor
import com.example.ui.theme.LocalAutColors
import java.time.LocalDate

@Composable
fun BooksScreen(
    state: AppState,
    ui: UiControlState,
    onLibLogin: () -> Unit,
    onBookClick: (String) -> Unit
) {
    val colors = LocalAutColors.current
    val today = LocalDate.now()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!state.lib.connected) {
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
                    Text("کتاب‌های امانتی", style = MaterialTheme.typography.titleMedium, color = colors.ink)
                    Text(
                        "با وارد شدن به کتابخانه دانشگاه، اپ فهرست کتاب‌های امانتی و مهلت بازگشت هر کدام را می‌خواند. مهلت هر کتاب در هفته‌ای که به آن می‌رسد روی برنامه هفتگی دیده می‌شود. اپ فقط می‌خواند و هرگز تمدید یا رزرو انجام نمی‌دهد.",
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
                            Text("۱. دکمه پایین را بزنید و گزینه «ورود به سیستم» را انتخاب کنید.", style = MaterialTheme.typography.bodySmall, color = colors.ink)
                            Text("۲. نام کاربری، رمز کتابخانه و کد امنیتی داخل عکس را وارد کنید.", style = MaterialTheme.typography.bodySmall, color = colors.ink)
                            Text("۳. پس از ورود به صفحه کاربری، برنامه خودکار کتاب‌ها را می‌خواند.", style = MaterialTheme.typography.bodySmall, color = colors.ink)
                        }
                    }
                    Button(
                        onClick = onLibLogin,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("lib_login_button"),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.accentInk)
                    ) {
                        Text("ورود به کتابخانه", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    }
                    if (ui.libNote.isNotBlank()) {
                        Text(ui.libNote, style = MaterialTheme.typography.bodySmall, color = colors.muted)
                    }
                }
            }
        } else {
            SyncStatusStrip(
                lastSync = state.lib.lastSync,
                busy = ui.libBusy,
                needLogin = ui.libNeedLogin,
                progressText = ui.libProgress,
                noteText = ui.libNote,
                onRelogin = onLibLogin
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                listOf(
                    BookKind.BOOK to "تمدید آنلاین ممکن",
                    BookKind.BOOK5 to "تمدید بعدی حضوری",
                    BookKind.LATE to "دیرکرد"
                ).forEach { (kind, label) ->
                    val bColors = bookColorsFor(kind)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(bColors.fg)
                        )
                        Text(label, style = MaterialTheme.typography.labelMedium, color = colors.muted)
                    }
                }
            }

            val sortedBooks = state.lib.books
                .map { b -> b to ScheduleEngine.bookInfo(b, state.lib, today) }
                .sortedWith(compareBy<Pair<com.example.domain.BookItem, com.example.domain.BookInfo>> { it.second.daysLeft == null }
                    .thenBy { it.second.daysLeft ?: Long.MAX_VALUE })

            if (sortedBooks.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.line),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "کتاب امانتی ندارید.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.muted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(24.dp)
                    )
                }
            } else {
                sortedBooks.forEach { (b, info) ->
                    val bColors = bookColorsFor(info.kind)
                    val dueStr = info.gregorianDue?.let { PersianCalendar.pfWeekdayDayMonth(it) } ?: b.due
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = colors.surface,
                        border = BorderStroke(1.dp, colors.line),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onBookClick(b.id) }
                            .testTag("book_card_${b.id}")
                    ) {
                        Column(
                            modifier = Modifier
                                .drawBehind {
                                    drawLine(
                                        color = bColors.fg,
                                        start = Offset(size.width - 2.5.dp.toPx(), 0f),
                                        end = Offset(size.width - 2.5.dp.toPx(), size.height),
                                        strokeWidth = 5.dp.toPx()
                                    )
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(b.title, style = MaterialTheme.typography.titleMedium, color = colors.ink)
                            Text(b.loc.ifBlank { "—" }, style = MaterialTheme.typography.bodySmall, color = colors.muted)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(dueStr, style = MaterialTheme.typography.bodySmall, color = colors.ink)
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(bColors.bg)
                                        .padding(horizontal = 9.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = ScheduleEngine.leftText(info.daysLeft),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = bColors.fg
                                    )
                                }
                            }
                            Text(
                                text = "تمدید آنلاین انجام‌شده: ${PersianCalendar.faDigits(info.renewCount)} از ${PersianCalendar.faDigits(ONLINE_MAX_RENEW)} · ${info.kind.label}",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.muted
                            )
                        }
                    }
                }
            }

            Text(
                text = "اگر پیش از نصب اپ تمدید کرده‌اید، تعداد را در صفحهٔ هر کتاب اصلاح کنید. تمدید را خودتان در سایت کتابخانه انجام دهید.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.muted
            )
        }
        Spacer(Modifier.height(24.dp))
    }
}
