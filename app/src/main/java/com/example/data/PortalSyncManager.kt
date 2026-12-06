package com.example.data

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import com.example.domain.BookItem
import com.example.domain.HOME_URL
import com.example.domain.ImportedPlace
import com.example.domain.LIB_URL
import com.example.domain.LMS_URL
import com.example.domain.LmsCourse
import com.example.domain.LmsItem
import com.example.domain.PlaceDef
import com.example.domain.ScheduleEngine
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.io.File

enum class SyncTarget(val url: String, val label: String) {
    FOOD(HOME_URL, "سایت رزرو دانشگاه"),
    LIB(LIB_URL, "کتابخانه دانشگاه"),
    LMS(LMS_URL, "سامانهٔ درس‌ها (مودل)")
}

sealed interface PortalSyncResult {
    data class FoodSuccess(
        val syncedAt: Long,
        val places: List<ImportedPlace>,
        val errors: List<String>,
        val unknownColors: Set<String>
    ) : PortalSyncResult

    data class LibSuccess(
        val syncedAt: Long,
        val books: List<BookItem>,
        val renewKey: String?
    ) : PortalSyncResult

    data class LmsSuccess(
        val syncedAt: Long,
        val items: List<LmsItem>,
        val courses: List<LmsCourse>,
        val months: List<String>,
        val errors: List<String>
    ) : PortalSyncResult

    data class AnalyzeSuccess(
        val fileName: String,
        val bytes: Int,
        val locationLabel: String
    ) : PortalSyncResult

    data class NeedLogin(val target: SyncTarget, val detail: String) : PortalSyncResult
    data class Failure(val target: SyncTarget, val detail: String) : PortalSyncResult
}

@Serializable
private data class RawSyncItem(
    val day: Int = -1,
    val label: String = "",
    val tip: String = "",
    val cls: String = "",
    val food: String = "",
    val date: String = ""
)

@Serializable
private data class RawSyncWeek(
    val offset: Int = 0,
    val start: String = "",
    val items: List<RawSyncItem> = emptyList()
)

@Serializable
private data class RawSyncPlace(
    val id: String = "",
    val type: String = "",
    val name: String = "",
    val weeks: List<RawSyncWeek> = emptyList()
)

class PortalSyncRunner(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true }

    fun logoutCookies(scope: String) {
        val cm = CookieManager.getInstance()
        when (scope) {
            "all" -> cm.removeAllCookies(null)
            "food" -> expireHostCookies(cm, "https://food.aut.ac.ir")
            "lib" -> expireHostCookies(cm, "https://digitallib.aut.ac.ir")
            "lms" -> expireHostCookies(cm, "https://courses.aut.ac.ir")
        }
        cm.flush()
    }

    private fun expireHostCookies(cm: CookieManager, origin: String) {
        val raw = cm.getCookie(origin) ?: return
        raw.split(";").forEach { part ->
            val name = part.substringBefore("=").trim()
            if (name.isNotEmpty()) {
                cm.setCookie(origin, "$name=; Max-Age=0; path=/")
            }
        }
    }

    suspend fun runSync(
        webView: WebView,
        target: SyncTarget,
        places: List<PlaceDef>,
        savedCred: SavedCredential?,
        onProgress: (String) -> Unit
    ): PortalSyncResult = withContext(Dispatchers.Main) {
        var result = executeSyncAttempt(webView, target, places, onProgress)
        if (result is PortalSyncResult.NeedLogin && savedCred != null && target != SyncTarget.LIB) {
            onProgress("تلاش برای ورود خودکار…")
            val autoLoggedIn = attemptAutoLogin(webView, target, savedCred)
            if (autoLoggedIn) {
                result = executeSyncAttempt(webView, target, places, onProgress)
            }
        }
        result
    }

    suspend fun runAnalyze(
        webView: WebView,
        target: SyncTarget,
        onProgress: (String) -> Unit
    ): PortalSyncResult = withContext(Dispatchers.Main) {
        onProgress("در حال اتصال برای تحلیل ساختار…")
        val loaded = loadPageAndWait(webView, target.url)
        if (!loaded) {
            return@withContext PortalSyncResult.Failure(target, "بارگذاری صفحه انجام نشد")
        }
        val script = readAsset("analyze.js")
        evalJs(webView, script)
        evalJs(webView, "window.__syncRes = null; window.__runAnalyze(${jsonString(target.name)});")
        val raw = pollResult(webView, onProgress = {}) ?: return@withContext PortalSyncResult.Failure(target, "تحلیل زمان‌بر شد")
        val obj = runCatching { json.decodeFromString(JsonObject.serializer(), raw) }.getOrNull()
            ?: return@withContext PortalSyncResult.Failure(target, "پاسخ نامعتبر از صفحه")
        val err = obj["error"]?.jsonPrimitive?.contentOrNull
        if (err != null) {
            val detail = obj["detail"]?.jsonPrimitive?.contentOrNull ?: err
            return@withContext PortalSyncResult.Failure(target, detail)
        }
        val reportJson = obj["report"]?.toString() ?: raw
        val bytes = reportJson.toByteArray(Charsets.UTF_8)
        val fileName = "autweek-${target.name.lowercase()}-${System.currentTimeMillis()}.json"
        val savedWhere = saveToDownloads(fileName, bytes)
        if (savedWhere == null) {
            PortalSyncResult.Failure(target, "ذخیره فایل گزارش در پوشه Download ممکن نشد")
        } else {
            PortalSyncResult.AnalyzeSuccess(fileName, bytes.size, savedWhere)
        }
    }

    private suspend fun executeSyncAttempt(
        webView: WebView,
        target: SyncTarget,
        places: List<PlaceDef>,
        onProgress: (String) -> Unit
    ): PortalSyncResult {
        onProgress("در حال اتصال به ${target.label}…")
        val loaded = loadPageAndWait(webView, target.url)
        if (!loaded) {
            return PortalSyncResult.Failure(target, "صفحه بارگذاری نشد. اینترنت را بررسی کنید و اگر فیلترشکن روشن است، خاموش کنید.")
        }

        val assetName = when (target) {
            SyncTarget.FOOD -> "sync.js"
            SyncTarget.LIB -> "library.js"
            SyncTarget.LMS -> "lms.js"
        }
        evalJs(webView, readAsset(assetName))
        when (target) {
            SyncTarget.FOOD -> {
                val placesJson = json.encodeToString(ListSerializer(PlaceDef.serializer()), places)
                evalJs(webView, "window.__runSync($placesJson);")
            }
            SyncTarget.LIB -> evalJs(webView, "window.__runLibrary();")
            SyncTarget.LMS -> evalJs(webView, "window.__runLms();")
        }

        val raw = pollResult(webView) { prog ->
            if (prog.isNotBlank()) onProgress("در حال خواندن: $prog")
        } ?: return PortalSyncResult.Failure(target, "زمان به‌روزرسانی به پایان رسید.")

        val obj = runCatching { json.decodeFromString(JsonObject.serializer(), raw) }.getOrNull()
            ?: return PortalSyncResult.Failure(target, "پاسخ سایت قابل خواندن نبود.")

        val err = obj["error"]?.jsonPrimitive?.contentOrNull
        if (err != null) {
            val detail = obj["detail"]?.jsonPrimitive?.contentOrNull ?: err
            return if (err == "LOGIN") PortalSyncResult.NeedLogin(target, detail)
            else PortalSyncResult.Failure(target, detail)
        }

        return when (target) {
            SyncTarget.FOOD -> parseFoodResponse(obj)
            SyncTarget.LIB -> parseLibResponse(obj)
            SyncTarget.LMS -> parseLmsResponse(obj)
        }
    }

    private fun parseFoodResponse(obj: JsonObject): PortalSyncResult {
        val syncedAt = obj["syncedAt"]?.jsonPrimitive?.longOrNull ?: System.currentTimeMillis()
        val errors = obj["errors"]?.jsonArray?.mapNotNull { it.jsonPrimitive.contentOrNull } ?: emptyList()
        val rawPlaces = obj["places"]?.let {
            runCatching { json.decodeFromJsonElement(ListSerializer(RawSyncPlace.serializer()), it) }.getOrNull()
        } ?: emptyList()

        val unknownColors = LinkedHashSet<String>()
        val imported = rawPlaces.map { p ->
            val weekMap = mutableMapOf(0 to emptyList<com.example.domain.ImportedItem>(), 1 to emptyList())
            p.weeks.forEach { w ->
                val converted = w.items.mapNotNull { raw ->
                    ScheduleEngine.convertRawItem(raw.day, raw.label, raw.tip, raw.cls, raw.food, raw.date)
                }
                converted.forEach { item ->
                    if (item.color.isNotEmpty() && item.color !in listOf("blue", "orange", "green")) {
                        unknownColors.add(item.color)
                    }
                }
                weekMap[w.offset] = converted
            }
            ImportedPlace(id = p.id, type = p.type, name = p.name, weeks = weekMap)
        }
        return PortalSyncResult.FoodSuccess(syncedAt, imported, errors, unknownColors)
    }

    private fun parseLibResponse(obj: JsonObject): PortalSyncResult {
        val syncedAt = obj["syncedAt"]?.jsonPrimitive?.longOrNull ?: System.currentTimeMillis()
        val renewKey = obj["renewKey"]?.jsonPrimitive?.contentOrNull
        val books = obj["books"]?.jsonArray?.mapNotNull { el ->
            val b = el.jsonObject
            val id = b["id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            BookItem(
                id = id,
                title = b["title"]?.jsonPrimitive?.contentOrNull ?: "",
                barcode = b["barcode"]?.jsonPrimitive?.contentOrNull ?: "",
                loc = b["loc"]?.jsonPrimitive?.contentOrNull ?: "",
                loan = b["loan"]?.jsonPrimitive?.contentOrNull ?: "",
                days = b["days"]?.jsonPrimitive?.intOrNull,
                due = b["due"]?.jsonPrimitive?.contentOrNull ?: "",
                late = b["late"]?.jsonPrimitive?.contentOrNull ?: "",
                resv = b["resv"]?.jsonPrimitive?.intOrNull ?: 0,
                rc = b["rc"]?.jsonPrimitive?.intOrNull
            )
        } ?: emptyList()
        return PortalSyncResult.LibSuccess(syncedAt, books, renewKey)
    }

    private fun parseLmsResponse(obj: JsonObject): PortalSyncResult {
        val syncedAt = obj["syncedAt"]?.jsonPrimitive?.longOrNull ?: System.currentTimeMillis()
        val errors = obj["errors"]?.jsonArray?.mapNotNull { it.jsonPrimitive.contentOrNull } ?: emptyList()
        val months = obj["months"]?.jsonArray?.mapNotNull { it.jsonPrimitive.contentOrNull } ?: emptyList()
        val items = obj["items"]?.jsonArray?.mapNotNull { el ->
            val it = el.jsonObject
            val id = it["id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            val start = it["start"]?.jsonPrimitive?.longOrNull ?: return@mapNotNull null
            LmsItem(
                id = id,
                kind = it["kind"]?.jsonPrimitive?.contentOrNull ?: "other",
                title = it["title"]?.jsonPrimitive?.contentOrNull ?: "",
                course = it["course"]?.jsonPrimitive?.contentOrNull ?: "",
                start = start,
                end = it["end"]?.jsonPrimitive?.longOrNull ?: start,
                point = it["point"]?.jsonPrimitive?.contentOrNull == "true",
                only = it["only"]?.jsonPrimitive?.contentOrNull ?: "",
                todo = it["todo"]?.jsonPrimitive?.contentOrNull?.toBooleanStrictOrNull(),
                actionName = it["actionName"]?.jsonPrimitive?.contentOrNull ?: ""
            )
        } ?: emptyList()
        val courses = obj["courses"]?.jsonArray?.mapNotNull { el ->
            val c = el.jsonObject
            val name = c["name"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            if (name.isBlank()) return@mapNotNull null
            LmsCourse(id = c["id"]?.jsonPrimitive?.contentOrNull ?: "", name = name)
        } ?: emptyList()
        return PortalSyncResult.LmsSuccess(syncedAt, items, courses, months, errors)
    }

    private suspend fun attemptAutoLogin(webView: WebView, target: SyncTarget, cred: SavedCredential): Boolean {
        if (target == SyncTarget.LMS) {
            val clickedSso = evalJsResult(
                webView,
                """
                (function(){
                  if (location.host.indexOf('courses.aut.ac.ir') < 0 || !/\/login\//i.test(location.pathname)) return 'SKIP';
                  var links = Array.prototype.slice.call(document.querySelectorAll('.login-identityproviders a, .potentialidp a, a[href*="cas" i], a[href*="sso" i], a[href*="oidc" i], a[href*="oauth2" i], a, button'));
                  for (var i = 0; i < links.length; i++) {
                    var el = links[i];
                    var txt = (el.textContent || '').replace(/\s+/g, ' ').trim();
                    var href = String(el.getAttribute('href') || '');
                    if (/یکپارچه|cas|sso|oidc|oauth2/i.test(txt + ' ' + href)) {
                      el.click();
                      return 'CLICKED_SSO';
                    }
                  }
                  return 'NO_SSO';
                })();
                """.trimIndent()
            )
            if (clickedSso.contains("CLICKED_SSO")) {
                delay(3500)
                val alreadyIn = evalJsResult(
                    webView,
                    "(function(){ return (location.host.indexOf('courses.aut.ac.ir') >= 0 && !/\\/login\\//i.test(location.pathname) && window.M && M.cfg && M.cfg.sesskey) ? 'IN' : 'OUT'; })();"
                )
                if (alreadyIn.contains("IN")) {
                    CookieManager.getInstance().flush()
                    return true
                }
            }
        }
        val u = jsonString(cred.username)
        val p = jsonString(cred.password)
        val script = """
            (function(){
              var pass = document.querySelector('input[type="password"]');
              if (!pass) return 'NOPASS';
              var form = pass.form || pass.closest('form');
              if (!form) return 'NOFORM';
              if (form.querySelector('img[src*="captcha" i], input[name*="captcha" i]')) return 'CAPTCHA';
              var user = form.querySelector('input[type="text"], input[type="email"], input[type="tel"], input[type="number"], input[name*="user" i], input[id*="user" i]');
              if (!user) return 'NOUSER';
              user.value = $u;
              user.dispatchEvent(new Event('input', {bubbles:true}));
              user.dispatchEvent(new Event('change', {bubbles:true}));
              pass.value = $p;
              pass.dispatchEvent(new Event('input', {bubbles:true}));
              pass.dispatchEvent(new Event('change', {bubbles:true}));
              var btn = form.querySelector('button[type="submit"], input[type="submit"]');
              if (btn) btn.click(); else form.submit();
              return 'SUBMITTED';
            })();
        """.trimIndent()
        val res = evalJsResult(webView, script)
        if (!res.contains("SUBMITTED")) return false
        delay(4000)
        CookieManager.getInstance().flush()
        return true
    }

    private suspend fun loadPageAndWait(webView: WebView, url: String): Boolean {
        val done = CompletableDeferred<Boolean>()
        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, finishedUrl: String?) {
                if (!done.isCompleted) done.complete(true)
            }

            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                return false
            }
        }
        webView.loadUrl(url)
        val start = System.currentTimeMillis()
        while (!done.isCompleted && System.currentTimeMillis() - start < 25_000L) {
            delay(200)
        }
        return done.isCompleted
    }

    private suspend fun pollResult(webView: WebView, onProgress: (String) -> Unit): String? {
        val start = System.currentTimeMillis()
        while (System.currentTimeMillis() - start < 120_000L) {
            delay(400)
            val prog = evalJsResult(webView, "window.__syncProg || ''").trim('"')
            if (prog.isNotBlank() && prog != "null") {
                onProgress(unescapeJsString(prog))
            }
            val raw = evalJsResult(webView, "window.__syncRes ? JSON.stringify(window.__syncRes) : ''")
            if (raw != "null" && raw != "\"\"" && raw.length > 2) {
                return decodeJsonStringLiteral(raw)
            }
        }
        return null
    }

    private suspend fun evalJs(webView: WebView, script: String) {
        val done = CompletableDeferred<Unit>()
        webView.evaluateJavascript(script) { if (!done.isCompleted) done.complete(Unit) }
        done.await()
    }

    private suspend fun evalJsResult(webView: WebView, script: String): String {
        val done = CompletableDeferred<String>()
        webView.evaluateJavascript(script) { value -> if (!done.isCompleted) done.complete(value ?: "null") }
        return done.await()
    }

    private fun readAsset(name: String): String =
        context.assets.open(name).bufferedReader(Charsets.UTF_8).use { it.readText() }

    private fun jsonString(s: String): String = json.encodeToString(String.serializer(), s)

    private fun decodeJsonStringLiteral(raw: String): String {
        return if (raw.startsWith("\"") && raw.endsWith("\"")) {
            runCatching { json.decodeFromString(String.serializer(), raw) }
                .getOrDefault(raw)
        } else raw
    }

    private fun unescapeJsString(s: String): String {
        return runCatching {
            json.decodeFromString(String.serializer(), "\"$s\"")
        }.getOrDefault(s)
    }

    private fun saveToDownloads(fileName: String, bytes: ByteArray): String? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, "application/json")
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
                resolver.openOutputStream(uri)?.use { it.write(bytes) }
                "در پوشه Download"
            } else {
                @Suppress("DEPRECATION")
                val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                dir.mkdirs()
                File(dir, fileName).writeBytes(bytes)
                "در پوشه Download"
            }
        }.getOrNull()
    }
}
