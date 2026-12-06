package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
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
import com.example.ui.components.SegmentedBlockBar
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

    val connectedTotal = listOf(state.connected, state.lms.connected, state.lib.connected).count { it }
    val nextPortal = when {
        !state.connected -> SyncTarget.FOOD
        !state.lms.connected -> SyncTarget.LMS
        !state.lib.connected -> SyncTarget.LIB
        else -> null
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Hero Split-Ticket Connection Hub Card (matching template ticket layout)
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = colors.surface,
            border = BorderStroke(1.dp, colors.line),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (connectedTotal > 0) colors.ok else colors.accent)
                        )
                        Text(
                            text = "راه‌اندازی اتصال سامانه‌ها",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.ink
                        )
                    }
                    Text(
                        text = "فیلترشکن (VPN) را خاموش کنید؛ برای سلف و درس‌ها از رمز سامانه یکپارچه استفاده کنید.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.muted
                    )
                    SegmentedBlockBar(
                        filledSteps = connectedTotal,
                        totalSteps = 3,
                        totalBlocks = 15
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = {
                                if (nextPortal != null) onOpenLogin(nextPortal)
                                else onSyncNow(SyncTarget.FOOD)
                            },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.accent,
                                contentColor = colors.accentInk
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier
                                .height(40.dp)
                                .testTag("settings_quick_connect_button")
                        ) {
                            Text(
                                text = when (nextPortal) {
                                    SyncTarget.FOOD -> "شروع گام ۱: سلف"
                                    SyncTarget.LMS -> "ادامه گام ۲: درس‌ها"
                                    SyncTarget.LIB -> "ادامه گام ۳: کتابخانه"
                                    null -> "به‌روزرسانی"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        TextButton(
                            onClick = onOpenConnectionGuide,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("settings_open_guide")
                        ) {
                            Text(
                                text = "راهنمای کامل",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.accent
                            )
                        }
                    }
                }

                // Perforated vertical divider + Lavender right wing
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .fillMaxHeight()
                        .drawBehind {
                            drawLine(
                                color = colors.line,
                                start = Offset(0f, 12f),
                                end = Offset(0f, size.height - 12f),
                                strokeWidth = 2f,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                            )
                        }
                )
                Box(
                    modifier = Modifier
                        .width(86.dp)
                        .fillMaxHeight()
                        .background(colors.lavenderSoft)
                        .padding(horizontal = 8.dp, vertical = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "${PersianCalendar.faDigits(connectedTotal)}/۳",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = colors.lavenderInk
                        )
                        Text(
                            text = if (connectedTotal == 3) "کامل" else "متصل",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.lavenderInk.copy(alpha = 0.85f)
                        )
                    }
                }
            }
        }

        // Prerequisite summary banner (Emerald-tinted reassuring note)
        Surface(
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, colors.okBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .background(Brush.horizontalGradient(listOf(colors.okBg, colors.okBgEnd)))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "روش کار بسیار ساده و امن است:",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.ok
                )
                Text(
                    text = "۱) فقط دکمه اتصال هر گام را بزنید و وارد حساب شوید — برنامه خودش ورود را تشخیص می‌دهد و برمی‌گردد.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.ink
                )
                Text(
                    text = "۲) با ورود به سلف و ذخیره امن رمز، سامانه درس‌ها نیز معمولاً خودکار وصل می‌شود.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.ink
                )
                Text(
                    text = "۳) برنامه فقط می‌خواند؛ هیچ تغییری در رزرو غذا، تکلیف یا امانت کتاب نمی‌دهد.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.ink
                )
            }
        }

        // 1. Food portal connection (Step 1)
        PortalSettingsCard(
            stepNumber = 1,
            title = "سلف و رزرو غذا",
            statusText = when {
                ui.foodBusy -> ui.foodProgress.ifBlank { "در حال خواندن…" }
                !state.connected -> "متصل نیست"
                ui.foodNeedLogin -> "نیاز به ورود دوباره"
                else -> "متصل"
            },
            lastSyncText = PersianCalendar.pfShortSync(state.lastSync),
            connected = state.connected,
            needLogin = ui.foodNeedLogin,
            busy = ui.foodBusy,
            autoEnabled = state.auto.food,
            onAutoChanged = { onSetAutoSync("food", it) },
            savedUser = state.credUser["food"],
            credNote = ui.credNotes["food"],
            credDisabledForCaptcha = false,
            onCredChanged = { onToggleCredCapture("food", it) },
            showStorageKv = true,
            stepInstructions = listOf(
                "ابتدا فیلترشکن (VPN) را خاموش کنید و دکمه «ورود و اتصال» پایین را بزنید.",
                "شماره دانشجویی و رمز سامانه یکپارچه را وارد کنید و دکمه ورود را بزنید.",
                "چند ثانیه صبر کنید تا صفحه برنامه غذایی باز شود؛ برنامه خودکار برمی‌گردد."
            ),
            description = "برنامه فقط رزروهای غذا، استخر و باشگاه را می‌خواند و هیچ رزروی را تغییر نمی‌دهد.",
            loginLabel = if (state.connected) "ورود دوباره به سلف" else "ورود و اتصال به سلف",
            syncLabel = "به‌روزرسانی حالا",
            logoutLabel = if (ui.foodLogoutArmed) "مطمئنید؟ دوباره بزنید" else "خروج و پاک کردن داده‌ها",
            onLogin = { onOpenLogin(SyncTarget.FOOD) },
            onSync = { onSyncNow(SyncTarget.FOOD) },
            onLogout = { onLogoutClick(SyncTarget.FOOD) },
            tagPrefix = "food"
        )

        // 2. LMS connection (Step 2)
        PortalSettingsCard(
            stepNumber = 2,
            title = "سامانهٔ درس‌ها (کورسز / مودل)",
            statusText = when {
                ui.lmsBusy -> ui.lmsProgress.ifBlank { "در حال خواندن…" }
                !state.lms.connected -> "متصل نیست"
                ui.lmsNeedLogin -> "نیاز به ورود دوباره"
                else -> "متصل"
            },
            lastSyncText = PersianCalendar.pfShortSync(state.lms.lastSync),
            connected = state.lms.connected,
            needLogin = ui.lmsNeedLogin,
            busy = ui.lmsBusy,
            autoEnabled = state.auto.lms,
            onAutoChanged = { onSetAutoSync("lms", it) },
            savedUser = state.credUser["lms"],
            credNote = ui.credNotes["lms"],
            credDisabledForCaptcha = false,
            onCredChanged = { onToggleCredCapture("lms", it) },
            showStorageKv = false,
            stepInstructions = listOf(
                "دکمه «ورود و اتصال» پایین را بزنید.",
                "در صفحه اول کورسز چیزی تایپ نکنید؛ فقط دکمه «ورود با سامانه یکپارچه» (یا دکمه کمکی بالای صفحه) را بزنید.",
                "اگر رمز خواست، همان شماره دانشجویی و رمز یکپارچه را بزنید تا بعد از ورود خودکار برگردد."
            ),
            description = "مهلت تمرین‌ها، بازهٔ کوئیزها و امتحان‌ها خوانده می‌شود. هیچ چیزی تحویل داده نمی‌شود.",
            loginLabel = if (state.lms.connected) "ورود دوباره به سامانهٔ درس‌ها" else "ورود و اتصال به درس‌ها",
            syncLabel = "به‌روزرسانی درس‌ها",
            logoutLabel = if (ui.lmsLogoutArmed) "مطمئنید؟ دوباره بزنید" else "خروج از سامانهٔ درس‌ها و پاک کردن مهلت‌ها",
            onLogin = { onOpenLogin(SyncTarget.LMS) },
            onSync = { onSyncNow(SyncTarget.LMS) },
            onLogout = { onLogoutClick(SyncTarget.LMS) },
            tagPrefix = "lms"
        )

        // 3. Library connection (Step 3)
        PortalSettingsCard(
            stepNumber = 3,
            title = "کتابخانه دیجیتال دانشگاه",
            statusText = when {
                ui.libBusy -> ui.libProgress.ifBlank { "در حال خواندن…" }
                !state.lib.connected -> "متصل نیست"
                ui.libNeedLogin -> "نیاز به ورود دوباره"
                else -> "متصل"
            },
            lastSyncText = PersianCalendar.pfShortSync(state.lib.lastSync),
            connected = state.lib.connected,
            needLogin = ui.libNeedLogin,
            busy = ui.libBusy,
            autoEnabled = state.auto.lib,
            onAutoChanged = { onSetAutoSync("lib", it) },
            savedUser = null,
            credNote = null,
            credDisabledForCaptcha = true,
            onCredChanged = {},
            showStorageKv = false,
            stepInstructions = listOf(
                "دکمه «ورود و اتصال» پایین را بزنید و روی گزینه «ورود به سیستم» کلیک کنید.",
                "نام کاربری، رمز کتابخانه و حروف کد امنیتی تصویری را وارد کنید.",
                "پس از ورود موفق، برنامه خودکار کتاب‌های امانتی و مهلت بازگشت را می‌خواند."
            ),
            description = "فهرست کتاب‌های امانتی و مهلت برگشت خوانده می‌شود. هیچ تمدید یا رزروی انجام نمی‌شود.",
            loginLabel = if (state.lib.connected) "ورود دوباره به کتابخانه" else "ورود و اتصال به کتابخانه",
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
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, colors.line)
                ) {
                    Text("پاک کردن شناسهٔ چت", color = colors.danger)
                }
            }
        }

        // 5. Theme
        SectionCard(title = "ظاهر برنامه") {
            val curTheme = ThemeMode.fromKey(state.theme)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ThemeMode.entries.forEach { mode ->
                    val selected = mode == curTheme
                    Surface(
                        shape = CircleShape,
                        color = if (selected) colors.accentContainer else colors.surfaceElevated,
                        border = BorderStroke(1.dp, if (selected) colors.accentBorder else colors.line),
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .clickable { onSetTheme(mode) }
                            .testTag("theme_option_${mode.key}")
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 10.dp),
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
        }

        // 6. Places
        SectionCard(title = "مکان‌های سلف و ورزش") {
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
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onTogglePlace(place.id, !checked) }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Checkbox(
                        checked = checked,
                        onCheckedChange = { onTogglePlace(place.id, it) },
                        colors = CheckboxDefaults.colors(
                            checkedColor = colors.accent,
                            checkmarkColor = colors.accentInk
                        )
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
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, colors.line)
                    ) {
                        Text("شروع ${PersianCalendar.fmtMin(startMin)}", style = MaterialTheme.typography.bodySmall, color = colors.ink)
                    }
                    OutlinedButton(
                        onClick = { mealTimePickerTarget = Triple(meal, false, endMin) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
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
                        shape = RoundedCornerShape(10.dp),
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
                shape = RoundedCornerShape(12.dp),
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
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.accentInk)
            ) {
                Text(if (ui.anaBusy) "در حال تحلیل…" else "شروع تحلیل")
            }
            OutlinedButton(
                onClick = { onAnalyze(SyncTarget.LMS) },
                enabled = !ui.anaBusy,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, colors.line)
            ) {
                Text("شروع تحلیل سامانهٔ درس‌ها", color = colors.ink)
            }
            OutlinedButton(
                onClick = { onAnalyze(SyncTarget.LIB) },
                enabled = !ui.anaBusy,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(12.dp),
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
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, colors.line)
            ) {
                Text(if (ui.showLog) "پنهان کردن گزارش" else "نمایش گزارش", color = colors.ink)
            }
            if (ui.showLog) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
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
        shape = RoundedCornerShape(16.dp),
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
    stepNumber: Int,
    title: String,
    statusText: String,
    lastSyncText: String,
    connected: Boolean,
    needLogin: Boolean,
    busy: Boolean,
    autoEnabled: Boolean,
    onAutoChanged: (Boolean) -> Unit,
    savedUser: String?,
    credNote: String?,
    credDisabledForCaptcha: Boolean,
    onCredChanged: (Boolean) -> Unit,
    showStorageKv: Boolean,
    stepInstructions: List<String>,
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
    var guideExpanded by remember(connected) { mutableStateOf(!connected) }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        border = BorderStroke(
            width = 1.dp,
            color = when {
                connected && !needLogin -> colors.okBorder
                needLogin -> colors.danger.copy(alpha = 0.6f)
                else -> colors.line
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(if (connected) colors.okBg else colors.accentContainer),
                    contentAlignment = Alignment.Center
                ) {
                    if (connected && !needLogin) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = "متصل",
                            tint = colors.ok,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Text(
                            text = PersianCalendar.faDigits(stepNumber),
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.accent
                        )
                    }
                }
                Text(
                    text = "گام ${PersianCalendar.faDigits(stepNumber)}: $title",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.ink,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = CircleShape,
                    color = when {
                        needLogin -> colors.late.bg
                        connected -> colors.okBg
                        else -> colors.surfaceElevated
                    }
                ) {
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = when {
                            needLogin -> colors.danger
                            connected -> colors.ok
                            else -> colors.muted
                        },
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }

            if (connected) {
                KvRow("آخرین به‌روزرسانی", lastSyncText)
            }

            // Expandable beginner step-by-step guide inside each Settings card
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = colors.surfaceElevated,
                border = BorderStroke(1.dp, colors.lineSoft),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { guideExpanded = !guideExpanded }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "راهنمای قدم‌به‌قدم ورود",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.accent
                        )
                        Icon(
                            imageVector = if (guideExpanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                            contentDescription = if (guideExpanded) "بستن راهنما" else "باز کردن راهنما",
                            tint = colors.muted
                        )
                    }
                    AnimatedVisibility(visible = guideExpanded) {
                        Column(
                            modifier = Modifier.padding(top = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            stepInstructions.forEachIndexed { idx, line ->
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(colors.accentContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = PersianCalendar.faDigits(idx + 1),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.ink
                                        )
                                    }
                                    Text(
                                        text = line,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.ink,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (connected) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onAutoChanged(!autoEnabled) },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Checkbox(
                        checked = autoEnabled,
                        onCheckedChange = onAutoChanged,
                        colors = CheckboxDefaults.colors(
                            checkedColor = colors.accent,
                            checkmarkColor = colors.accentInk
                        )
                    )
                    Text(
                        "با باز کردن برنامه، خودکار به‌روزرسانی شود",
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
                        Checkbox(
                            checked = hasSaved,
                            onCheckedChange = onCredChanged,
                            colors = CheckboxDefaults.colors(
                                checkedColor = colors.accent,
                                checkmarkColor = colors.accentInk
                            )
                        )
                        Text(
                            text = "ذخیرهٔ رمز و ورود خودکار " + if (hasSaved) "($savedUser)" else "(رمز فقط رمزنگاری‌شده در همین گوشی می‌ماند)",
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
                KvRow("محل ذخیره داده‌ها", "فقط روی همین گوشی")
            }
            Text(description, style = MaterialTheme.typography.bodySmall, color = colors.muted)

            Button(
                onClick = onLogin,
                enabled = !busy,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("${tagPrefix}_login_button"),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.accent,
                    contentColor = colors.accentInk
                )
            ) {
                Text(loginLabel, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            }
            if (connected) {
                OutlinedButton(
                    onClick = onSync,
                    enabled = !busy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("${tagPrefix}_sync_button"),
                    shape = CircleShape,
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
                    shape = CircleShape,
                    border = BorderStroke(1.dp, colors.line)
                ) {
                    Text(logoutLabel, color = colors.danger)
                }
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
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, color = colors.ink)
    }
}
