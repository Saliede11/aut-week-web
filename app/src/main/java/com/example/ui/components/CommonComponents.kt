package com.example.ui.components

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.SyncTarget
import com.example.domain.BookKind
import com.example.domain.EventType
import com.example.domain.PersianCalendar
import com.example.ui.SyncTask
import com.example.ui.theme.EventColors
import com.example.ui.theme.LocalAutColors
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

@Composable
fun eventColorsFor(type: EventType): EventColors {
    val c = LocalAutColors.current
    return when (type) {
        EventType.FOOD -> c.food
        EventType.POOL -> c.pool
        EventType.GYM -> c.gym
        EventType.ME -> c.me
        EventType.CLASS -> c.cls
        EventType.ASG -> c.asg
        EventType.QUIZ -> c.quiz
        EventType.EXAM -> c.exam
        EventType.BOOK -> c.book
    }
}

@Composable
fun bookColorsFor(kind: BookKind): EventColors {
    val c = LocalAutColors.current
    return when (kind) {
        BookKind.BOOK -> c.book
        BookKind.BOOK5 -> c.book5
        BookKind.LATE -> c.late
    }
}

@Composable
fun SegmentedBlockBar(
    filledSteps: Int,
    totalSteps: Int,
    totalBlocks: Int = 18,
    modifier: Modifier = Modifier
) {
    val colors = LocalAutColors.current
    val ratio = if (totalSteps > 0) (filledSteps.toFloat() / totalSteps).coerceIn(0f, 1f) else 0f
    val litCount = kotlin.math.round(ratio * totalBlocks).toInt().coerceIn(0, totalBlocks)
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        for (i in 0 until totalBlocks) {
            val lit = i < litCount
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(8.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(if (lit) colors.accent else colors.line)
            )
        }
    }
}

@Composable
fun SyncStatusStrip(
    lastSync: Long,
    busy: Boolean,
    needLogin: Boolean,
    progressText: String,
    noteText: String,
    onRelogin: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAutColors.current
    val syncLabel = if (lastSync > 0L) PersianCalendar.pfShortSync(lastSync) else "—"
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, if (needLogin && !busy) colors.danger.copy(alpha = 0.55f) else colors.line)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (needLogin) colors.danger else colors.ok)
            )
            val display = when {
                busy -> progressText.ifBlank { "در حال به‌روزرسانی…" }
                needLogin -> "نشست ورود منقضی شده است"
                else -> "آخرین به‌روزرسانی: $syncLabel" + if (noteText.isNotBlank()) " · $noteText" else ""
            }
            Text(
                text = display,
                style = MaterialTheme.typography.bodySmall,
                color = if (needLogin && !busy) colors.danger else colors.muted,
                modifier = Modifier.weight(1f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (needLogin && !busy) {
                Surface(
                    shape = CircleShape,
                    color = colors.accentContainer,
                    border = BorderStroke(1.dp, colors.accentBorder),
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onRelogin)
                        .testTag("relogin_chip")
                ) {
                    Text(
                        text = "ورود دوباره",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.ink,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun WeekSegmentedSwitch(
    selectedWeek: Int,
    onSelectWeek: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAutColors.current
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        listOf(0 to "این هفته", 1 to "هفته بعد").forEach { (idx, label) ->
            val selected = selectedWeek == idx
            Surface(
                shape = CircleShape,
                color = if (selected) colors.accentContainer else colors.surface,
                border = BorderStroke(1.dp, if (selected) colors.accentBorder else colors.line),
                modifier = Modifier
                    .weight(1f)
                    .clip(CircleShape)
                    .clickable { onSelectWeek(idx) }
                    .testTag("week_switch_$idx")
            ) {
                Box(
                    modifier = Modifier.padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (selected) colors.ink else colors.muted
                    )
                }
            }
        }
    }
}

@Composable
fun CategoryFilterRow(
    typesToShow: List<EventType>,
    counts: Map<EventType, Int>,
    visible: Map<EventType, Boolean>,
    onToggle: (EventType) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAutColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        typesToShow.forEach { type ->
            val isOn = visible[type] ?: true
            val evColors = eventColorsFor(type)
            val count = counts[type] ?: 0
            Surface(
                shape = CircleShape,
                color = if (isOn) colors.accentContainer else colors.surface,
                border = BorderStroke(1.dp, if (isOn) colors.accentBorder else colors.line),
                modifier = Modifier
                    .alpha(if (isOn) 1f else 0.55f)
                    .clip(CircleShape)
                    .clickable { onToggle(type) }
                    .testTag("filter_chip_${type.key}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .then(
                                if (isOn) Modifier.background(evColors.fg)
                                else Modifier.border(1.5.dp, evColors.fg, CircleShape)
                            )
                    )
                    Text(
                        text = "${type.label} ${PersianCalendar.faDigits(count)}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isOn) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (isOn) colors.ink else colors.muted
                    )
                }
            }
        }
    }
}

private class CredentialCaptureBridge(
    private val onCapture: (String, String, Boolean) -> Unit
) {
    @JavascriptInterface
    fun onFormSubmit(user: String, pass: String, hasCaptcha: Boolean) {
        onCapture(user, pass, hasCaptcha)
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun PortalLoginDialog(
    target: SyncTarget,
    armedCaptureSource: String?,
    hasSavedSiblingSso: Boolean = false,
    onCredentialsCaptured: (String, String, String, Boolean) -> Unit,
    onDismiss: (startSyncNow: Boolean) -> Unit
) {
    val colors = LocalAutColors.current
    var loadingProgress by remember { mutableStateOf(0) }
    var currentUrl by remember { mutableStateOf(target.url) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var saveCreds by remember(target) { mutableStateOf(target != SyncTarget.LIB && armedCaptureSource != null) }
    val saveCredsState by rememberUpdatedState(saveCreds)
    val captureSourceState by rememberUpdatedState(armedCaptureSource)
    var showHelp by remember { mutableStateOf(false) }
    var autoDetected by remember { mutableStateOf(false) }
    var finished by remember { mutableStateOf(false) }

    fun finishDialog(startSync: Boolean) {
        if (finished) return
        finished = true
        if (startSync) {
            CookieManager.getInstance().flush()
        }
        onDismiss(startSync)
    }

    val detectScript = remember(target) {
        when (target) {
            SyncTarget.FOOD -> """
                (function(){
                  if (location.host.indexOf('food.aut.ac.ir') < 0) return 'NO';
                  if (/login/i.test(location.pathname)) return 'NO';
                  if (document.querySelector('input[type="password"]')) return 'NO';
                  if (document.querySelector('table.summeryTable, .DesktopView, .PhoneView, #TopDateDiv') || /\/Reserves/i.test(location.pathname)) return 'OK';
                  return 'NO';
                })();
            """.trimIndent()
            SyncTarget.LMS -> """
                (function(){
                  if (location.host.indexOf('courses.aut.ac.ir') < 0) return 'NO';
                  if (/\/login\//i.test(location.pathname)) return 'NO';
                  if (document.querySelector('input[type="password"]')) return 'NO';
                  if (document.body && document.body.classList.contains('notloggedin')) return 'NO';
                  if (window.M && M.cfg && M.cfg.sesskey) return 'OK';
                  return 'NO';
                })();
            """.trimIndent()
            SyncTarget.LIB -> """
                (function(){
                  if (location.host.indexOf('digitallib.aut.ac.ir') < 0) return 'NO';
                  if (document.querySelector('input[type="password"]')) return 'NO';
                  var txt = (document.body ? document.body.innerText : '').replace(/ي/g,'ی').replace(/ك/g,'ک');
                  if (document.querySelector('#LendDocsList') || txt.indexOf('مدارک امانتی') >= 0) return 'OK';
                  return 'NO';
                })();
            """.trimIndent()
        }
    }

    LaunchedEffect(webViewRef, target) {
        val wv = webViewRef ?: return@LaunchedEffect
        while (!finished && !autoDetected) {
            delay(950)
            val result = withTimeoutOrNull(1400L) {
                val done = CompletableDeferred<String>()
                wv.evaluateJavascript(detectScript) { value ->
                    if (!done.isCompleted) done.complete(value ?: "")
                }
                done.await()
            } ?: ""
            if (result.trim('"') == "OK") {
                autoDetected = true
                delay(650)
                finishDialog(true)
            }
        }
    }

    val liveGuide = when (target) {
        SyncTarget.FOOD -> "۱. شماره دانشجویی و رمز یکپارچه را بزنید  ←  ۲. پس از باز شدن صفحه رزرو، برنامه خودکار برمی‌گردد."
        SyncTarget.LMS -> if (hasSavedSiblingSso) {
            "حساب یکپارچه از قبل آماده است: فقط دکمهٔ «ورود با سامانه یکپارچه» را بزنید تا خیلی سریع وصل شود."
        } else {
            "۱. دکمهٔ «ورود با سامانه یکپارچه» را بزنید (در کادر اول چیزی ننویسید)  ←  ۲. با رمز یکپارچه وارد شوید."
        }
        SyncTarget.LIB -> "۱. شماره دانشجویی، رمز کتابخانه و کد امنیتی تصویر را بزنید  ←  ۲. برنامه خودکار کتاب‌ها را می‌خواند."
    }

    val showLmsSsoHelper = target == SyncTarget.LMS &&
        currentUrl.contains("courses.aut.ac.ir/login", ignoreCase = true) &&
        !autoDetected

    Dialog(
        onDismissRequest = { finishDialog(false) },
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = true)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = colors.bg
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.surface)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = { finishDialog(false) },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("login_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "بستن صفحه ورود",
                            tint = colors.ink
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = target.label,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = currentUrl,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = { webViewRef?.reload() },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("login_reload_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "بارگذاری مجدد صفحه",
                            tint = colors.ink
                        )
                    }
                    IconButton(
                        onClick = { showHelp = !showHelp },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("login_help_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                            contentDescription = "راهنمای رفع مشکل ورود",
                            tint = if (showHelp) colors.accent else colors.ink
                        )
                    }
                }
                if (loadingProgress in 1..99) {
                    LinearProgressIndicator(
                        progress = { loadingProgress / 100f },
                        modifier = Modifier.fillMaxWidth(),
                        color = colors.accent
                    )
                }

                // Live step-by-step guidance banner for the active portal
                Surface(
                    color = colors.today,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = liveGuide,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = colors.ink
                        )
                        if (showLmsSsoHelper) {
                            OutlinedButton(
                                onClick = {
                                    webViewRef?.evaluateJavascript(
                                        """
                                        (function(){
                                          var links = Array.prototype.slice.call(document.querySelectorAll('.login-identityproviders a, .potentialidp a, a[href*="cas" i], a[href*="sso" i], a[href*="oidc" i], a[href*="oauth2" i], a, button'));
                                          for (var i = 0; i < links.length; i++) {
                                            var el = links[i];
                                            var txt = (el.textContent || '').replace(/\s+/g, ' ').trim();
                                            var href = String(el.getAttribute('href') || '');
                                            if (/یکپارچه|cas|sso|oidc|oauth2/i.test(txt + ' ' + href)) {
                                              el.click();
                                              return 'CLICKED';
                                            }
                                          }
                                          return 'NONE';
                                        })();
                                        """.trimIndent(),
                                        null
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                                    .testTag("login_lms_sso_helper"),
                                shape = RoundedCornerShape(9.dp),
                                border = BorderStroke(1.dp, colors.accent)
                            ) {
                                Text(
                                    text = "زدن خودکار دکمه «ورود با سامانه یکپارچه»",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.accent
                                )
                            }
                        }
                    }
                }

                AnimatedVisibility(visible = showHelp) {
                    Surface(
                        color = colors.surface,
                        border = BorderStroke(1.dp, colors.line),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "راهنمای رفع مشکل:",
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.ink
                            )
                            Text(
                                text = "• اگر صفحه سفید ماند یا خطا داد، فیلترشکن (VPN) را خاموش کنید و دکمه چرخش بالا را بزنید.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.muted
                            )
                            Text(
                                text = "• اگر وارد حساب شدید اما صفحه به برنامه برنگشت، دکمه «ورود انجام شد» پایین صفحه را بزنید.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.muted
                            )
                        }
                    }
                }

                AndroidView(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            val cm = CookieManager.getInstance()
                            cm.setAcceptCookie(true)
                            cm.setAcceptThirdPartyCookies(this, true)
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.useWideViewPort = true
                            settings.loadWithOverviewMode = true
                            addJavascriptInterface(
                                CredentialCaptureBridge { user, pass, hasCaptcha ->
                                    val src = captureSourceState
                                    if (saveCredsState && src != null) {
                                        onCredentialsCaptured(src, user, pass, hasCaptcha)
                                    }
                                },
                                "AutCredBridge"
                            )
                            webViewClient = object : WebViewClient() {
                                override fun onPageFinished(view: WebView?, url: String?) {
                                    if (url != null) currentUrl = url
                                    cm.flush()
                                    if (captureSourceState != null) {
                                        view?.evaluateJavascript(
                                            """
                                            (function(){
                                              if (window.__autHooked) return;
                                              window.__autHooked = true;
                                              function captureForm(f) {
                                                if (!f) return;
                                                var pass = f.querySelector('input[type="password"]');
                                                if (!pass || !pass.value) return;
                                                var cap = !!f.querySelector('img[src*="captcha" i], input[name*="captcha" i]');
                                                var user = f.querySelector('input[type="text"], input[type="email"], input[type="tel"], input[type="number"], input[name*="user" i], input[id*="user" i]');
                                                if (window.AutCredBridge && user && user.value) {
                                                  window.AutCredBridge.onFormSubmit(user.value, pass.value, cap);
                                                }
                                              }
                                              document.addEventListener('submit', function(ev) {
                                                captureForm(ev.target);
                                              }, true);
                                              document.addEventListener('click', function(ev) {
                                                var btn = ev.target && ev.target.closest ? ev.target.closest('button[type="submit"], input[type="submit"], button') : null;
                                                if (btn && btn.form) captureForm(btn.form);
                                              }, true);
                                            })();
                                            """.trimIndent(),
                                            null
                                        )
                                    }
                                }

                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?
                                ): Boolean = false
                            }
                            webChromeClient = object : android.webkit.WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    loadingProgress = newProgress
                                }
                            }
                            webViewRef = this
                            loadUrl(target.url)
                        }
                    }
                )

                Surface(
                    color = colors.surface,
                    tonalElevation = 2.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (autoDetected) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.me.bg)
                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = "ورود تشخیص داده شد",
                                    tint = colors.ok
                                )
                                Text(
                                    text = "ورود با موفقیت تشخیص داده شد! در حال خواندن اطلاعات…",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.ok
                                )
                            }
                        } else {
                            if (target != SyncTarget.LIB) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { saveCreds = !saveCreds }
                                        .testTag("login_save_cred_row"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Checkbox(
                                        checked = saveCreds,
                                        onCheckedChange = { saveCreds = it }
                                    )
                                    Text(
                                        text = "ذخیره امن رمز در همین گوشی (برای به‌روزرسانی خودکار بعدی)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.ink,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            } else {
                                Text(
                                    text = "پس از وارد کردن کد امنیتی و دیدن صفحه کتابخانه، برنامه خودکار برمی‌گردد.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.muted
                                )
                            }
                            Button(
                                onClick = { finishDialog(true) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("login_done_button"),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.accent,
                                    contentColor = colors.accentInk
                                ),
                                contentPadding = PaddingValues(horizontal = 16.dp)
                            ) {
                                Text("ورود انجام شد (خواندن اطلاعات)", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun PortalSyncWebViewHost(
    activeTask: SyncTask?,
    onExecuteTask: suspend (WebView, SyncTask) -> Unit
) {
    if (activeTask == null) return
    val context = LocalContext.current
    val webView = remember {
        WebView(context).apply {
            val cm = CookieManager.getInstance()
            cm.setAcceptCookie(true)
            cm.setAcceptThirdPartyCookies(this, true)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            webView.stopLoading()
            webView.destroy()
        }
    }

    AndroidView(
        factory = { webView },
        modifier = Modifier
            .size(1.dp)
            .alpha(0f)
    )

    LaunchedEffect(activeTask) {
        onExecuteTask(webView, activeTask)
    }
}
