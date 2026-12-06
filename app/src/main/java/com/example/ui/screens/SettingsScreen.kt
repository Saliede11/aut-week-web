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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.SyncTarget
import com.example.domain.AppState
import com.example.domain.EventType
import com.example.domain.PLACES
import com.example.domain.PersianCalendar
import com.example.domain.ThemeMode
import com.example.ui.UiControlState
import com.example.ui.theme.LocalAutColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    state: AppState,
    ui: UiControlState,
    onOpenConnectionGuide: () -> Unit,
    onOpenLogin: (SyncTarget) -> Unit,
    onSyncNow: (SyncTarget) -> Unit,
    onLogoutClick: (SyncTarget) -> Unit,
    onSetAutoSync: (String, Boolean) -> Unit,
    onToggleCredCapture: (String, Boolean) -> Unit,
    onForgetChat: () -> Unit,
    onSetTheme: (ThemeMode) -> Unit,
    onTogglePlace: (String, Boolean) -> Unit,
    onUpdateMealTime: (String, String, String) -> Unit,
    onAddPersonal: () -> Unit,
    onDeletePersonal: (Long) -> Unit,
    onAnalyze: (SyncTarget) -> Unit,
    onToggleLog: () -> Unit
) {
    val colors = LocalAutColors.current
    var mealTimePickerTarget by remember { mutableStateOf<Triple<String, Boolean, Int>?>(null) }

    mealTimePickerTarget?.let { (mealName, isStart, initialMin) ->
        val pickerState = rememberTimePickerState(
            initialHour = (initialMin / 60).coerceIn(0, 23),
            initialMinute = (initialMin % 60).coerceIn(0, 59),
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { mealTimePickerTarget = null },
            title = { Text("$mealName · ${if (isStart) "شروع" else "پایان"}") },
            text = {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    TimePicker(state = pickerState)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val cur = state.meals[mealName] ?: listOf("08:00", "09:00")
                    val picked = "%02d:%02d".format(pickerState.hour, pickerState.minute)
                    if (isStart) onUpdateMealTime(mealName, picked, cur[1])
                    else onUpdateMealTime(mealName, cur[0], picked)
                    mealTimePickerTarget = null
                }) { Text("تأیید") }
            },
            dismissButton = {
                TextButton(onClick = { mealTimePickerTarget = null }) { Text("انصراف") }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        val connectedTotal = listOf(state.connected, state.lms.connected, state.lib.connected).count { it }
        SectionCard(title = "راه‌اندازی سریع و راهنمای اتصال") {
            KvRow("سامانه‌های متصل", "${PersianCalendar.faDigits(connectedTotal)} از ۳")
            Text(
                "اگر می‌خواهید همه سامانه‌ها را با راهنمای قدم‌به‌قدم و بدون سردرگمی وصل کنید، از اینجا شروع کنید.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.muted
            )
            OutlinedButton(
                onClick = onOpenConnectionGuide,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("settings_open_guide"),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, colors.accent)
            ) {
                Text("باز کردن راهنمای اتصال گام‌به‌گام", color = colors.accent)
            }
        }

        // 1. Food portal connection
        PortalSettingsCard(
            title = "اتصال به سایت دانشگاه",
            statusText = when {
                !state.connected -> "متصل نیست"
                ui.foodNeedLogin -> "نیاز به ورود دوباره"
                else -> "متصل"
            },
            lastSyncText = PersianCalendar.pfShortSync(state.lastSync),
            connected = state.connected,
            autoEnabled = state.auto.food,
            onAutoChanged = { onSetAutoSync("food", it) },
            savedUser = state.credUser["food"],
            credNote = ui.credNotes["food"],
            credDisabledForCaptcha = false,
            onCredChanged = { onToggleCredCapture("food", it) },
            showStorageKv = true,
            description = "اپ فقط اطلاعات رزروها را می‌خواند و هیچ رزروی را ثبت، لغو یا تغییر نمی‌دهد. پس از ورود، برنامه خودش صفحه را تشخیص می‌دهد.",
            loginLabel = if (state.connected) "ورود دوباره به سایت" else "ورود به سایت",
            syncLabel = "به‌روزرسانی حالا",
            logoutLabel = if (ui.foodLogoutArmed) "مطمئنید؟ دوباره بزنید" else "خروج و پاک کردن داده‌ها",
            onLogin = { onOpenLogin(SyncTarget.FOOD) },
            onSync = { onSyncNow(SyncTarget.FOOD) },
            onLogout = { onLogoutClick(SyncTarget.FOOD) },
            tagPrefix = "food"
        )

        // 2. LMS connection
        PortalSettingsCard(
            title = "سامانهٔ درس‌ها (مودل)",
            statusText = when {
                !state.lms.connected -> "متصل نیست"
                ui.lmsNeedLogin -> "نیاز به ورود دوباره"
                else -> "متصل"
            },
            lastSyncText = PersianCalendar.pfShortSync(state.lms.lastSync),
            connected = state.lms.connected,
            autoEnabled = state.auto.lms,
            onAutoChanged = { onSetAutoSync("lms", it) },
            savedUser = state.credUser["lms"],
            credNote = ui.credNotes["lms"],
            credDisabledForCaptcha = false,
            onCredChanged = { onToggleCredCapture("lms", it) },
            showStorageKv = false,
            description = "مهلت تمرین‌ها، بازهٔ کوئیزها و امتحان‌ها خوانده می‌شود. در صفحهٔ ورود، دکمهٔ «ورود با سامانه یکپارچه» را بزنید تا اپ خودکار اطلاعات را بخواند.",
            loginLabel = if (state.lms.connected) "ورود دوباره به سامانهٔ درس‌ها" else "ورود به سامانهٔ درس‌ها",
            syncLabel = "به‌روزرسانی درس‌ها",
            logoutLabel = if (ui.lmsLogoutArmed) "مطمئنید؟ دوباره بزنید" else "خروج از سامانهٔ درس‌ها و پاک کردن مهلت‌ها",
            onLogin = { onOpenLogin(SyncTarget.LMS) },
            onSync = { onSyncNow(SyncTarget.LMS) },
            onLogout = { onLogoutClick(SyncTarget.LMS) },
            tagPrefix = "lms"
        )

        // 3. Library connection
        PortalSettingsCard(
            title = "کتابخانه دانشگاه",
            statusText = when {
                !state.lib.connected -> "متصل نیست"
                ui.libNeedLogin -> "نیاز به ورود دوباره"
                else -> "متصل"
            },
            lastSyncText = PersianCalendar.pfShortSync(state.lib.lastSync),
            connected = state.lib.connected,
            autoEnabled = state.auto.lib,
            onAutoChanged = { onSetAutoSync("lib", it) },
            savedUser = null,
            credNote = null,
            credDisabledForCaptcha = true,
            onCredChanged = {},
            showStorageKv = false,
            description = "اپ فهرست کتاب‌های امانتی و مهلت بازگشت را می‌خواند. ورود کتابخانه جدا از ورود سایت رزرو است. هیچ تمدید یا رزروی انجام نمی‌شود.",
            loginLabel = if (state.lib.connected) "ورود دوباره به کتابخانه" else "ورود به کتابخانه",
            syncLabel = "به‌روزرسانی کتاب‌ها",
            logoutLabel = if (ui.libLogoutArmed) "مطمئنید؟ دوباره بزنید" else "خروج از کتابخانه و پاک کردن کتاب‌ها",
            onLogin = { onOpenLogin(SyncTarget.LIB) },
            onSync = { onSyncNow(SyncTarget.LIB) },
            onLogout = { onLogoutClick(SyncTarget.LIB) },
            tagPrefix = "lib"
        )

        // 4. Chat forget section
        if (state.chat.token.isNotBlank() || state.chat.consent) {
            SectionCard(title = "چت") {
                Text(
                    text = "نام مستعار: ${state.chat.nick.ifBlank { "—" }}. با «پاک کردن شناسهٔ چت»، این دستگاه و همهٔ پیام‌هایش از سرور پاک می‌شود.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.muted
                )
                OutlinedButton(
                    onClick = onForgetChat,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("settings_forget_chat"),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, colors.line)
                ) {
                    Text("پاک کردن شناسهٔ چت", color = colors.danger)
                }
            }
        }

        // 5. Theme
        SectionCard(title = "ظاهر") {
            val curTheme = ThemeMode.fromKey(state.theme)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.lineSoft)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ThemeMode.entries.forEach { mode ->
                    val selected = mode == curTheme
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) colors.surface else Color.Transparent)
                            .clickable { onSetTheme(mode) }
                            .padding(vertical = 8.dp)
                            .testTag("theme_option_${mode.key}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (selected) colors.ink else colors.muted
                        )
                    }
                }
            }
        }

        // 6. Places
        SectionCard(title = "مکان‌ها") {
            Text(
                "فقط مکان‌های انتخاب‌شده از سایت خوانده می‌شوند. هر مکان دو درخواست خواندن می‌فرستد.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.muted
            )
            PLACES.forEach { place ->
                val checked = state.places.contains(place.id)
                val typeLabel = EventType.fromKey(place.type).label
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onTogglePlace(place.id, !checked) }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Checkbox(
                        checked = checked,
                        onCheckedChange = { onTogglePlace(place.id, it) }
                    )
                    Text(
                        text = "${place.name} ($typeLabel)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.ink
                    )
                }
            }
        }

        // 7. Meal hours
        SectionCard(title = "ساعت وعده‌ها") {
            Text(
                "سایت فقط نام وعده را می‌دهد. ساعت درست برای شما را بگذارید.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.muted
            )
            listOf("صبحانه", "ناهار", "شام").forEach { meal ->
                val times = state.meals[meal] ?: listOf("08:00", "09:00")
                val startMin = PersianCalendar.toMin(times[0])
                val endMin = PersianCalendar.toMin(times[1])
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = meal,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = colors.ink,
                        modifier = Modifier.weight(0.8f)
                    )
                    OutlinedButton(
                        onClick = { mealTimePickerTarget = Triple(meal, true, startMin) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(9.dp),
                        border = BorderStroke(1.dp, colors.line)
                    ) {
                        Text("شروع ${PersianCalendar.fmtMin(startMin)}", style = MaterialTheme.typography.bodySmall, color = colors.ink)
                    }
                    OutlinedButton(
                        onClick = { mealTimePickerTarget = Triple(meal, false, endMin) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(9.dp),
                        border = BorderStroke(1.dp, colors.line)
                    ) {
                        Text("پایان ${PersianCalendar.fmtMin(endMin)}", style = MaterialTheme.typography.bodySmall, color = colors.ink)
                    }
                }
            }
        }

        // 8. Personal events
        SectionCard(title = "برنامه شخصی") {
            if (state.personal.isEmpty()) {
                Text(
                    "هنوز چیزی اضافه نکرده‌اید. از دکمه افزودن یا از زمان‌های خالی در نمای روز استفاده کنید.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.muted
                )
            } else {
                state.personal.forEach { p ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = colors.me.bg,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = (if (p.kind == "class") "کلاس: " else "") + "${p.title} · ${PersianCalendar.DAYS[p.day]} ${PersianCalendar.fmtMin(p.start)}–${PersianCalendar.fmtMin(p.end)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.me.fg,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { onDeletePersonal(p.id) }) {
                                Text("حذف", color = colors.me.fg, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
            OutlinedButton(
                onClick = onAddPersonal,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("settings_add_personal"),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, colors.line)
            ) {
                Text("افزودن به برنامه شخصی", color = colors.ink)
            }
        }

        // 9. Structure analysis tools
        SectionCard(title = "تحلیل ساختار سایت") {
            Text(
                "اپ صفحه رزرو را کامل بررسی می‌کند و نتیجه را در یک فایل در پوشه Download ذخیره می‌کند. این کار فقط می‌خواند. فایل ممکن است نام شما را داشته باشد، پس قبل از ارسال نگاهش کنید.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.muted
            )
            Button(
                onClick = { onAnalyze(SyncTarget.FOOD) },
                enabled = !ui.anaBusy,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.accentInk)
            ) {
                Text(if (ui.anaBusy) "در حال تحلیل…" else "شروع تحلیل")
            }
            OutlinedButton(
                onClick = { onAnalyze(SyncTarget.LMS) },
                enabled = !ui.anaBusy,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, colors.line)
            ) {
                Text("شروع تحلیل سامانهٔ درس‌ها", color = colors.ink)
            }
            OutlinedButton(
                onClick = { onAnalyze(SyncTarget.LIB) },
                enabled = !ui.anaBusy,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, colors.line)
            ) {
                Text("شروع تحلیل کتابخانه", color = colors.ink)
            }
            if (ui.anaNote.isNotBlank()) {
                Text(ui.anaNote, style = MaterialTheme.typography.bodySmall, color = colors.muted)
            }
        }

        // 10. Diagnostic log
        SectionCard(title = "گزارش خطا") {
            Text(
                "اگر چیزی درست نمایش داده نشد، این گزارش را برای پشتیبان بفرستید. قبل از ارسال متن را بخوانید.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.muted
            )
            OutlinedButton(
                onClick = onToggleLog,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("settings_toggle_log"),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, colors.line)
            ) {
                Text(if (ui.showLog) "پنهان کردن گزارش" else "نمایش گزارش", color = colors.ink)
            }
            if (ui.showLog) {
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = colors.bg,
                    border = BorderStroke(1.dp, colors.line),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Text(
                            text = state.log.joinToString("\n").ifBlank { "گزارشی نیست." },
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.5.sp,
                            lineHeight = 18.sp,
                            color = colors.ink,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun SectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    val colors = LocalAutColors.current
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
            Text(title, style = MaterialTheme.typography.titleMedium, color = colors.ink)
            content()
        }
    }
}

@Composable
private fun PortalSettingsCard(
    title: String,
    statusText: String,
    lastSyncText: String,
    connected: Boolean,
    autoEnabled: Boolean,
    onAutoChanged: (Boolean) -> Unit,
    savedUser: String?,
    credNote: String?,
    credDisabledForCaptcha: Boolean,
    onCredChanged: (Boolean) -> Unit,
    showStorageKv: Boolean,
    description: String,
    loginLabel: String,
    syncLabel: String,
    logoutLabel: String,
    onLogin: () -> Unit,
    onSync: () -> Unit,
    onLogout: () -> Unit,
    tagPrefix: String
) {
    val colors = LocalAutColors.current
    SectionCard(title = title) {
        KvRow("وضعیت", statusText)
        KvRow("آخرین به‌روزرسانی", lastSyncText)
        if (connected) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onAutoChanged(!autoEnabled) },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Checkbox(checked = autoEnabled, onCheckedChange = onAutoChanged)
                Text(
                    "با باز کردن برنامه، خودکار به‌روزرسانی شود (اگر تیک نباشد، فقط وقتی خودتان بزنید)",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.ink
                )
            }
            if (credDisabledForCaptcha) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .alpha(0.6f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Checkbox(checked = false, onCheckedChange = null, enabled = false)
                    Text(
                        "ذخیرهٔ رمز و ورود خودکار (برای کتابخانه ممکن نیست؛ ورود آن کد امنیتی دارد)",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.muted
                    )
                }
            } else {
                val hasSaved = !savedUser.isNullOrBlank()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onCredChanged(!hasSaved) },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Checkbox(checked = hasSaved, onCheckedChange = onCredChanged)
                    Text(
                        text = "ذخیرهٔ رمز و ورود خودکار " + if (hasSaved) "($savedUser)" else "(رمز فقط رمزنگاری‌شده در حافظهٔ خصوصی همین گوشی می‌ماند)",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.ink
                    )
                }
                if (!credNote.isNullOrBlank()) {
                    Text(credNote, style = MaterialTheme.typography.bodySmall, color = colors.muted)
                }
            }
        }
        if (showStorageKv) {
            KvRow("ذخیره داده", "فقط روی همین گوشی")
        }
        Text(description, style = MaterialTheme.typography.bodySmall, color = colors.muted)
        Button(
            onClick = onLogin,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("${tagPrefix}_login_button"),
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.accentInk)
        ) {
            Text(loginLabel)
        }
        if (connected) {
            OutlinedButton(
                onClick = onSync,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("${tagPrefix}_sync_button"),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, colors.line)
            ) {
                Text(syncLabel, color = colors.ink)
            }
            OutlinedButton(
                onClick = onLogout,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("${tagPrefix}_logout_button"),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, colors.line)
            ) {
                Text(logoutLabel, color = colors.danger)
            }
        }
    }
}

@Composable
private fun KvRow(key: String, value: String) {
    val colors = LocalAutColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(key, style = MaterialTheme.typography.bodySmall, color = colors.muted)
        Text(value, style = MaterialTheme.typography.bodySmall, color = colors.ink)
    }
}
