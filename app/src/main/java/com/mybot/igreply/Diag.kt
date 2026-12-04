package com.mybot.igreply

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Keeps the last few crashes on the phone so a broken build can be diagnosed without a PC. */
object Crash {
    private const val KEY = "crashLog"
    private fun stamp(): String = SimpleDateFormat("MM-dd HH:mm", Locale.US).format(Date())

    fun note(c: Context, tag: String, e: Throwable) {
        try {
            val line = "${stamp()} [$tag] ${e.javaClass.simpleName}: ${e.message ?: ""}"
            val where = e.stackTrace.firstOrNull()?.let { " @ ${it.fileName}:${it.lineNumber}" } ?: ""
            val old = Store.getS(c, KEY, "")
            Store.setS(c, KEY, (line + where + "\n" + old).take(3000))
        } catch (_: Throwable) { }
    }

    fun text(c: Context): String = Store.getS(c, KEY, "")
    fun clear(c: Context) = Store.setS(c, KEY, "")
}

@Composable
fun DiagScreen(c: Context, go: (Int) -> Unit = {}) {
    var tick by remember { mutableStateOf(0) }
    val access = remember(tick) { hasAccess(c) }
    val listenerAt = remember(tick) { Store.getS(c, "listenerAt", "0").toLongOrNull() ?: 0L }
    val lastNotif = remember(tick) { Store.getS(c, "lastNotif", "0").toLongOrNull() ?: 0L }
    val replyable = remember(tick) { Store.getB(c, "replyable", false) }
    val rules = remember(tick) { Store.rules(c).size }
    val crashes = remember(tick) { Crash.text(c) }
    val fmt = SimpleDateFormat("MM-dd HH:mm", Locale.US)

    val ar = remember { Store.getS(c, "lang", "ar") == "ar" }
    fun s2(a: String, e: String) = if (ar) a else e
    fun ago(t: Long): String {
        if (t <= 0L) return s2("مفيش", "none")
        val m = (System.currentTimeMillis() - t) / 60000
        return when {
            m < 1 -> s2("دلوقتي", "just now")
            m < 60 -> s2("من $m دقيقة", "$m min ago")
            else -> s2("من ${m / 60} ساعة", "${m / 60} h ago")
        }
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            AppCard(borderColor = if (access) OkGreen else ErrRed) {
                Title(tr("🩺 التشخيص", "🩺 Diagnostics"))
                Text(tr("إذن الإشعارات: ", "Notification access: ") + if (access) tr("مفعّل ✓", "granted ✓") else tr("مقفول ✗", "off ✗"),
                    color = if (access) OkGreen else ErrRed)
                Text(tr("الخدمة متصلة: ", "Listener connected: ") + ago(listenerAt))
                val seenAt = remember(tick) { Store.getS(c, "seenAt", "0").toLongOrNull() ?: 0L }
                val seenStage = remember(tick) { Store.getS(c, "seenStage", "") }
                val seenTitle = remember(tick) { Store.getS(c, "seenTitle", "") }
                val seenParsed = remember(tick) { Store.getI(c, "seenParsed", 0) }
                val seenN = remember(tick) { Store.getI(c, "seenN", 0) }
                val seenHour = remember(tick) {
                    val cut = System.currentTimeMillis() - 3600_000L
                    Store.seenEx(c).count { it.optLong("t") > cut }
                }
                Text(tr("آخر إشعار من إنستجرام: ", "Last Instagram notification: ") + ago(lastNotif))
                Text(tr("إشعارات شوفها التطبيق: $seenN · آخر ساعة: $seenHour", "Notifications seen: $seenN · last hour: $seenHour"))
                val summaryN = remember(tick) { Store.getI(c, "seen_summary", 0) }
                val noTextN = remember(tick) { Store.getI(c, "seen_no_text", 0) }
                Text(tr("عدّادات بس من غير نص: $summaryN · وصل ومفيهوش نص: $noTextN",
                    "Counters with no text: $summaryN · arrived with no text: $noTextN"),
                    style = MaterialTheme.typography.bodySmall)
                Text(tr("آخر واحد: ", "Last one: ") + ago(seenAt) + " · " + when (seenStage) {
                    "parsed" -> tr("اتقرأ $seenParsed رسالة", "read $seenParsed message(s)")
                    "no_text" -> tr("وصل بس مفيهوش نص", "arrived with no text")
                    else -> tr("لسه مفيش", "none yet")
                })
                if (seenTitle.isNotBlank()) Text(tr("من: ", "From: ") + seenTitle, style = MaterialTheme.typography.bodySmall)
                Text(tr("فيه زرار رد: ", "Had a reply button: ") + if (replyable) tr("أيوه", "yes") else tr("لأ", "no"))
                Text(tr("عدد القواعد: $rules", "Rules: $rules"),
                    color = if (rules == 0) ErrRed else MaterialTheme.colorScheme.onSurface)
                if (rules == 0) {
                    Text(tr("مفيش قواعد، فالبوت بيرد على أوامر الألعاب بس (زي !guess و!top) ومش بيرد على الكلام العادي.",
                        "No rules, so the bot only answers game commands (!guess, !top) and stays quiet on normal talk."),
                        style = MaterialTheme.typography.bodySmall, color = ErrRed)
                    OutlinedButton({ go(0) }) { Text(tr("افتح شاشة القواعد", "Open the rules screen")) }
                }
                Text(tr("الزرار الرئيسي: ", "Master switch: ") + if (Ui.masterOn) tr("شغال", "on") else tr("مقفول", "off"))
                Text(tr("الألعاب: ", "Games: ") + if (Store.getB(c, "gamesOn", true)) tr("شغالة", "on") else tr("مقفولة", "off"))
                Text(tr("النسخة: ", "Version: ") + "2.6.0")
                if (!access) {
                    Button({ c.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }) {
                        Text(tr("افتح إعدادات الإشعارات وفعّل Replix", "Open notification access and turn Replix on"))
                    }
                }
                OutlinedButton({ tick++ }) { Text(tr("تحديث الفحص", "Check again")) }
                OutlinedButton({
                    try {
                        android.service.notification.NotificationListenerService.requestRebind(
                            android.content.ComponentName(c, ReplyService::class.java))
                    } catch (_: Throwable) { }
                    tick++
                }) { Text(tr("أعد ربط الخدمة", "Reconnect the listener")) }
            }
        }
        item {
            AppCard {
                Title(tr("آخر الأعطال", "Recent crashes"))
                Text(if (crashes.isBlank()) tr("مفيش أعطال مسجلة.", "No crashes recorded.") else crashes,
                    style = MaterialTheme.typography.bodySmall)
                if (crashes.isNotBlank()) TextButton({ Crash.clear(c); tick++ }) { Text(tr("مسح", "Clear")) }
            }
        }
        item {
            AppCard {
                Title(tr("آخر إشعارات إنستجرام", "Last Instagram notifications"))
                val rows = remember(tick) { Store.seenEx(c) }
                if (rows.isEmpty()) Text(tr("لسه مفيش إشعارات.", "No notifications yet."))
                rows.forEach { o ->
                    val ts = fmt.format(Date(o.optLong("t")))
                    val kind = if (o.optBoolean("s")) tr("ملخص", "summary") else tr("عادي", "normal")
                    Text("$ts · $kind · ${tr("رسايل", "msgs")} ${o.optInt("m")} · ${if (o.optBoolean("a")) tr("فيه رد", "reply ok") else tr("مفيش رد", "no reply")}",
                        style = MaterialTheme.typography.bodySmall)
                    Text("   ${o.optString("n")} · ${o.optString("x")}", style = MaterialTheme.typography.bodySmall)
                }
                Hint(tr("لو العدد ده مش بيزيد وإنت بتجرب، يبقى إنستجرام مش بيبعت إشعارات: إما الشات مكتوم، أو إنستجرام مفتوح على الشاشة (إنستجرام مبيشتغلش وهو مفتوح).",
                    "If this number stops growing while you test, Instagram is not posting notifications: the chat is muted, or Instagram is open on screen."))
                Hint(tr("لو كل السطور مكتوب عليها «ملخص» و«رسايل 0»، يبقى إنستجرام مش بيبعت نص الرسايل في الجروب ده.",
                    "If every line says summary and msgs 0, Instagram is not sending the message text for that group."))
            }
        }
        item {
            AppCard {
                Title(tr("آخر الرسايل", "Recent messages"))
                val logs = Store.logs(c).take(6)
                if (logs.isEmpty()) Text(tr("مفيش سجل.", "No history."))
                logs.forEach { e ->
                    val when_ = fmt.format(Date(e.time))
                    Text("$when_ · ${e.sender} · ${e.error.ifBlank { if (e.ok) tr("اترد", "replied") else tr("متردش", "no reply") }}",
                        style = MaterialTheme.typography.bodySmall)
                }
                Hint(tr("لو الخدمة مش متصلة وإذن الإشعارات مفعّل، اقفل التطبيق وافتحه تاني أو أعد تشغيل الموبايل.",
                    "If access is on but the listener is not connected, close and reopen the app or restart the phone."))
            }
        }
    }
}
