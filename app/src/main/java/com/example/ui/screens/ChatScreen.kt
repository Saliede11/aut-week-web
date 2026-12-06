package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.ChatUiState
import com.example.domain.AppState
import com.example.domain.PersianCalendar
import com.example.ui.theme.LocalAutColors

@Composable
fun ChatScreen(
    state: AppState,
    chatState: ChatUiState,
    onGoSettings: () -> Unit,
    onAcceptConsent: () -> Unit,
    onRetry: () -> Unit,
    onSetNick: (String) -> Unit,
    onSendMessage: (String, () -> Unit) -> Unit,
    onReportMessage: (Long) -> Unit
) {
    val colors = LocalAutColors.current
    val unlocked = state.connected && state.lastSync > 0L

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        when {
            !unlocked -> {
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
                        Text("چت دانشجوها", style = MaterialTheme.typography.titleMedium, color = colors.ink)
                        Text(
                            "چت فقط برای دانشجوهای دانشگاه است و بعد از اولین به‌روزرسانی موفق سایت رزرو غذا باز می‌شود.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.muted
                        )
                        Button(
                            onClick = onGoSettings,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("chat_go_settings"),
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.accentInk)
                        ) {
                            Text("رفتن به تنظیمات", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            !state.chat.consent -> {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.line),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("قبل از ورود به چت", style = MaterialTheme.typography.titleMedium, color = colors.ink)
                        val rules = listOf(
                            "با یک نام مستعار حرف می‌زنید. نام، شمارهٔ دانشجویی و رمز شما هرگز به چت نمی‌رسد.",
                            "سرور فقط این‌ها را نگه می‌دارد: یک شناسهٔ تصادفی دستگاه، نوع دستگاه (اندروید)، نسخهٔ سیستم‌عامل و برنامه، زمان اولین و آخرین استفاده، و نام مستعار شما.",
                            "هر پیام ۲۴ ساعت بعد پاک می‌شود. سازندهٔ برنامه از ابزار مدیریت فقط آمار کلی و فهرست همان اطلاعات فنی دستگاه‌ها را می‌بیند، نه متن پیام‌ها را.",
                            "هر دستگاه روزی ۱۰۰ نویسه می‌تواند بنویسد. لینک و آیدی ممنوع است. پیام نامناسب را می‌توانید گزارش کنید؛ با سه گزارش پنهان می‌شود.",
                            "رزروها و اطلاعات سایت‌های دانشگاه به چت فرستاده نمی‌شود. اطلاعات شخصی خودتان را در پیام ننویسید.",
                            "هر وقت خواستید در تنظیمات «پاک کردن شناسهٔ چت» را بزنید تا دستگاه و پیام‌هایتان از سرور پاک شود."
                        )
                        rules.forEach { rule ->
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("•", color = colors.accent, style = MaterialTheme.typography.bodySmall)
                                Text(rule, style = MaterialTheme.typography.bodySmall, color = colors.ink)
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Button(
                            onClick = onAcceptConsent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("chat_consent_button"),
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.accentInk)
                        ) {
                            Text("می‌پذیرم و وارد می‌شوم", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            state.chat.token.isBlank() || chatState.me == null -> {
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
                        Text("چت دانشجوها", style = MaterialTheme.typography.titleMedium, color = colors.ink)
                        Text(
                            text = chatState.error.ifBlank { "در حال اتصال…" },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (chatState.error.isNotBlank()) colors.danger else colors.muted
                        )
                        if (chatState.error.isNotBlank()) {
                            Button(
                                onClick = onRetry,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("chat_retry_button"),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.accentInk)
                            ) {
                                Text("تلاش دوباره")
                            }
                        }
                    }
                }
            }

            chatState.me.nick.isBlank() -> {
                var nickInput by rememberSaveable { mutableStateOf("") }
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
                        Text("نام مستعار", style = MaterialTheme.typography.titleMedium, color = colors.ink)
                        Text(
                            "این نام برای همه دیده می‌شود. می‌تواند هر چیزی باشد، به‌جز نام و شمارهٔ دانشجویی خودتان.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.muted
                        )
                        OutlinedTextField(
                            value = nickInput,
                            onValueChange = { if (it.length <= 20) nickInput = it },
                            placeholder = { Text("مثلاً ستارهٔ شمالی") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { onSetNick(nickInput) }),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("chat_nick_input")
                        )
                        if (chatState.error.isNotBlank()) {
                            Text(chatState.error, style = MaterialTheme.typography.bodySmall, color = colors.danger)
                        }
                        Button(
                            onClick = { onSetNick(nickInput) },
                            enabled = !chatState.busy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("chat_nick_submit"),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.accentInk)
                        ) {
                            Text("ثبت نام مستعار")
                        }
                    }
                }
            }

            else -> {
                val me = chatState.me
                var draft by rememberSaveable { mutableStateOf("") }
                val listState = rememberLazyListState()
                LaunchedEffect(chatState.messages.size) {
                    if (chatState.messages.isNotEmpty()) {
                        listState.animateScrollToItem(chatState.messages.lastIndex)
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.line),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "شما: ${me.nick}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.ink
                            )
                            Text(
                                text = "باقی‌مانده امروز: ${PersianCalendar.faDigits(me.remaining)} از ${PersianCalendar.faDigits(me.limit)} نویسه",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.muted
                            )
                        }
                        HorizontalDivider(color = colors.line)

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 240.dp, max = 380.dp)
                                .background(colors.bg)
                        ) {
                            if (chatState.messages.isEmpty()) {
                                Text(
                                    text = "هنوز پیامی نیست. اولین نفر باشید.\nپیام‌ها ۲۴ ساعت بعد پاک می‌شوند.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.muted,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .padding(16.dp)
                                )
                            } else {
                                LazyColumn(
                                    state = listState,
                                    contentPadding = PaddingValues(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    items(chatState.messages, key = { it.id }) { m ->
                                        val mine = m.nick == me.nick
                                        Column(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalAlignment = if (mine) Alignment.End else Alignment.Start
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = if (mine) colors.me.bg else colors.surface,
                                                border = if (mine) null else BorderStroke(1.dp, colors.line),
                                                modifier = Modifier.widthIn(max = 300.dp)
                                            ) {
                                                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                    ) {
                                                        Text(
                                                            text = m.nick,
                                                            style = MaterialTheme.typography.labelMedium,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = if (mine) colors.me.fg else colors.ink
                                                        )
                                                        Text(
                                                            text = PersianCalendar.pfClockTime(m.ts),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = colors.muted
                                                        )
                                                        if (!mine) {
                                                            TextButton(
                                                                onClick = { onReportMessage(m.id) },
                                                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                                                                modifier = Modifier.height(24.dp)
                                                            ) {
                                                                Text("گزارش", fontSize = MaterialTheme.typography.labelSmall.fontSize, color = colors.muted)
                                                            }
                                                        }
                                                    }
                                                    Text(
                                                        text = m.text,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = if (mine) colors.me.fg else colors.ink
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (chatState.error.isNotBlank() || chatState.info.isNotBlank()) {
                            Text(
                                text = chatState.error.ifBlank { chatState.info },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (chatState.error.isNotBlank()) colors.danger else colors.ok,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }

                        HorizontalDivider(color = colors.line)

                        val charCount = draft.codePointCount(0, draft.length)
                        val leftAfter = me.remaining - charCount
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            OutlinedTextField(
                                value = draft,
                                onValueChange = { if (it.codePointCount(0, it.length) <= 100) draft = it },
                                placeholder = { Text("پیام شما (حداکثر ۱۰۰ نویسه)") },
                                maxLines = 3,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("chat_message_input")
                            )
                            Button(
                                onClick = { onSendMessage(draft) { draft = "" } },
                                enabled = charCount > 0 && leftAfter >= 0 && !chatState.busy,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("chat_send_button"),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.accentInk)
                            ) {
                                Text("ارسال")
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${PersianCalendar.faDigits(charCount)} / ۱۰۰",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.muted
                            )
                            Text(
                                text = "بعد از ارسال: ${PersianCalendar.faDigits(leftAfter)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (leftAfter < 0) colors.danger else colors.muted
                            )
                        }
                    }
                }
                Text(
                    text = "پیام‌ها ۲۴ ساعت بعد پاک می‌شوند. فقط با نام مستعار دیده می‌شوید.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.muted
                )
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
