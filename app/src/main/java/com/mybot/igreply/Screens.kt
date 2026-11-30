package com.mybot.igreply

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat

private val pad = PaddingValues(16.dp)
private val gap = Arrangement.spacedBy(10.dp)

fun hasAccess(c: Context) =
    NotificationManagerCompat.getEnabledListenerPackages(c).contains(c.packageName)

// ============================ Answer replacements ============================
@Composable
fun ReplacementsScreen(c: Context) {
    var list by remember { mutableStateOf(Store.replacements(c)) }
    fun save(l: List<Replacement>) { list = l; Store.saveReplacements(c, l) }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = pad, verticalArrangement = gap) {
        item {
            Hint(tr("اكتب النص الأصلي والبديل. بيتطبق على كل الردود قبل الإرسال.",
                "Set original and replacement text. Applied to every reply before sending."))
        }
        itemsIndexed(list) { i, rp ->
            AppCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(rp.from, { v -> save(list.toMutableList().also { it[i] = rp.copy(from = v) }) },
                        Modifier.weight(1f), label = { Text(tr("الأصلي", "Original")) })
                    OutlinedTextField(rp.to, { v -> save(list.toMutableList().also { it[i] = rp.copy(to = v) }) },
                        Modifier.weight(1f), label = { Text(tr("البديل", "Replacement")) })
                    TextButton({ save(list.filterIndexed { j, _ -> j != i }) }) { Text("✕") }
                }
            }
        }
        item { Button({ save(list + Replacement("", "")) }) { Text("+ " + tr("إضافة", "Add")) } }
    }
}

// ============================ Test your rules ============================
@Composable
fun TestScreen(c: Context) {
    var msg by remember { mutableStateOf("") }
    var sender by remember { mutableStateOf("Ahmed") }
    var group by remember { mutableStateOf(false) }
    var isNew by remember { mutableStateOf(false) }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = pad, verticalArrangement = gap) {
        item {
            AppCard {
                OutlinedTextField(msg, { msg = it }, Modifier.fillMaxWidth(),
                    label = { Text(tr("اكتب رسالة تجريبية", "Type a test message")) })
                OutlinedTextField(sender, { sender = it }, Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text(tr("اسم المرسل", "Sender name")) })
                SwitchRow(tr("محادثة مجموعة", "Group chat"), group) { group = it }
                SwitchRow(tr("شخص جديد (للترحيب)", "New contact (for welcome rules)"), isNew) { isNew = it }
                Hint(tr("الاحتمالية وشرط 'بعد قاعدة سابقة' بيتم تجاهلهم في التجربة.",
                    "Probability and the 'after an earlier rule' condition are ignored in tests."))
            }
        }
        if (msg.isNotBlank()) {
            val rules = Store.rules(c)
            val results = rules.map { it to Engine.check(c, it, msg, sender, group, isNew, emptyMap(), true) }
            val fired = results.filter { it.second == null }.map { it.first }
            item {
                AppCard {
                    if (fired.isEmpty()) {
                        Text(tr("مفيش قاعدة هتشتغل — البوت مش هيرد.", "No rule will fire — the bot will not reply."), color = ErrRed)
                    } else {
                        val first = fired.first()
                        Text(tr("القاعدة اللي هتشتغل: ", "Rule that will fire: ") +
                            first.name.ifBlank { first.keywords }, fontWeight = FontWeight.Bold, color = OkGreen)
                        Engine.buildReplies(c, first, sender).forEach { Text("→ $it") }
                        if (fired.size > 1) Hint(
                            tr("⚠ تعارض: ${fired.size} قواعد مطابقة، الأولى بس هي اللي بترد.",
                                "⚠ Conflict: ${fired.size} rules match; only the first one replies.")
                        )
                    }
                }
            }
            items(results) { (r, why) ->
                AppCard {
                    Text(r.name.ifBlank { r.keywords.ifBlank { "—" } }, fontWeight = FontWeight.Bold)
                    if (why == null) Text(tr("✓ مطابقة", "✓ Matches"), color = OkGreen)
                    else Text("✗ " + reasonText(why), color = ErrRed)
                }
            }
        }
    }
}

// ============================ Reply history ============================
@Composable
fun HistoryScreen(c: Context) {
    var q by remember { mutableStateOf("") }
    var onlyFail by remember { mutableStateOf(false) }
    var all by remember { mutableStateOf(Store.logs(c)) }
    val shown = all.filter {
        (!onlyFail || !it.ok) && (q.isBlank() || it.sender.contains(q, true) ||
            it.incoming.contains(q, true) || it.reply.contains(q, true) || it.rule.contains(q, true))
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = pad, verticalArrangement = gap) {
        item {
            AppCard {
                OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text(tr("بحث", "Search")) })
                SwitchRow(tr("الفاشلة فقط", "Failed only"), onlyFail) { onlyFail = it }
                TextButton({ Store.clearLogs(c); all = emptyList() }) { Text(tr("حذف السجل", "Clear history")) }
            }
        }
        if (shown.isEmpty()) item { Hint(tr("السجل فاضي.", "History is empty.")) }
        items(shown) { e ->
            AppCard {
                Text(e.sender, fontWeight = FontWeight.Bold)
                Hint(tr("استلام", "Received") + ": " + fmtDate(e.time) + "   " + tr("إرسال", "Sent") + ": " + fmtDate(e.sentAt))
                Text(tr("وارد", "Incoming") + ": " + e.incoming)
                Text(tr("رد", "Reply") + ": " + e.reply)
                Hint(tr("القاعدة", "Rule") + ": " + e.rule)
                if (e.ok) Text(tr("✓ تم الإرسال", "✓ Sent"), color = OkGreen)
                else Text("✗ " + tr("فشل", "Failed") + ": " + reasonText(e.error), color = ErrRed)
            }
        }
    }
}

// ============================ Statistics ============================
@Composable
fun StatsScreen(c: Context) {
    val recv = Store.getI(c, "recv", 0)
    val ok = Store.getI(c, "ok", 0)
    val fail = Store.getI(c, "fail", 0)
    val week = Store.lastDays(c, "ok_", 7)
    val month = Store.lastDays(c, "ok_", 30).sum()
    val rules = Store.rules(c)
    val top = Store.ruleUse(c).entries.sortedByDescending { it.value }.take(5)
    val mx = maxOf(1, week.maxOrNull() ?: 0)

    LazyColumn(Modifier.fillMaxSize(), contentPadding = pad, verticalArrangement = gap) {
        item {
            AppCard {
                Title(tr("الإجمالي", "Totals"))
                Text(tr("رسائل مستلمة", "Messages received") + ": $recv")
                Text(tr("ردود ناجحة", "Successful replies") + ": $ok", color = OkGreen)
                Text(tr("ردود فاشلة", "Failed replies") + ": $fail", color = ErrRed)
            }
        }
        item {
            AppCard {
                Title(tr("النشاط (ردود ناجحة)", "Activity (successful replies)"))
                Text(tr("اليوم", "Today") + ": ${week[0]}   " + tr("آخر 7 أيام", "Last 7 days") + ": ${week.sum()}   " +
                    tr("آخر 30 يوم", "Last 30 days") + ": $month")
                Row(Modifier.fillMaxWidth().height(110.dp), horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.Bottom) {
                    week.forEach { v ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("$v", fontSize = 10.sp)
                            Box(Modifier.width(18.dp).height((6 + 70f * v / mx).dp)
                                .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(4.dp)))
                        }
                    }
                }
            }
        }
        item {
            AppCard {
                Title(tr("أكثر القواعد استخدامًا", "Most used rules"))
                if (top.isEmpty()) Hint(tr("لسه مفيش بيانات.", "No data yet."))
                top.forEach { (id, n) ->
                    val r = rules.firstOrNull { it.id == id }
                    Text((r?.name?.ifBlank { r.keywords } ?: "?") + ": $n")
                }
            }
        }
    }
}

// ============================ Settings ============================
@Composable
fun SettingsScreen(c: Context, lang: String, theme: Int, onLang: (String) -> Unit, onTheme: (Int) -> Unit) {
    var enabled by remember { mutableStateOf(Store.getB(c, "enabled", true)) }
    var ign by remember { mutableStateOf(Store.getS(c, "ignoredGlobal", "")) }
    var confirm by remember { mutableStateOf(false) }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = pad, verticalArrangement = gap) {
        item {
            AppCard {
                Title(tr("اللغة", "Language"))
                RadioRow("العربية", lang == "ar") { onLang("ar") }
                RadioRow("English", lang == "en") { onLang("en") }
            }
        }
        item {
            AppCard {
                Title(tr("المظهر", "Appearance"))
                RadioRow(tr("داكن", "Dark"), theme == 0) { onTheme(0) }
                RadioRow(tr("فاتح", "Light"), theme == 1) { onTheme(1) }
            }
        }
        item {
            AppCard {
                Title(tr("الرد التلقائي", "Auto reply"))
                SwitchRow(tr("تشغيل Replix", "Replix enabled"), enabled) { enabled = it; Store.setB(c, "enabled", it) }
                OutlinedTextField(ign, { ign = it; Store.setS(c, "ignoredGlobal", it) }, Modifier.fillMaxWidth(),
                    label = { Text(tr("أشخاص مستثنين من كل القواعد", "Contacts ignored by all rules")) })
                Hint(tr("افصل الأسماء بفاصلة.", "Separate names with commas."))
            }
        }
        item {
            AppCard {
                Title(tr("الصلاحيات", "Permissions"))
                Text(if (hasAccess(c)) tr("الوصول للإشعارات: مفعّل ✓", "Notification access: granted ✓")
                else tr("الوصول للإشعارات: غير مفعّل", "Notification access: not granted"),
                    color = if (hasAccess(c)) OkGreen else ErrRed)
                Button({ c.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }) {
                    Text(tr("فتح إعدادات الإشعارات", "Open notification access settings"))
                }
            }
        }
        item {
            AppCard {
                Title(tr("إدارة البيانات", "Data"))
                Hint(tr("كل البيانات محفوظة على جهازك فقط.", "All data is stored on your device only."))
                OutlinedButton({ confirm = true }) { Text(tr("حذف كل القواعد والبيانات", "Delete all rules and data")) }
            }
        }
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text(tr("متأكد؟", "Are you sure?")) },
        text = { Text(tr("هيتحذف كل حاجة ومش هتقدر ترجعها.", "Everything will be deleted and cannot be restored.")) },
        confirmButton = {
            TextButton({ Store.resetAll(c); confirm = false; (c as? Activity)?.recreate() }) { Text(tr("حذف", "Delete")) }
        },
        dismissButton = { TextButton({ confirm = false }) { Text(tr("إلغاء", "Cancel")) } }
    )
}

// ============================ Automation ============================
@Composable
fun AutomationScreen(c: Context) {
    var enabled by remember { mutableStateOf(Store.getB(c, "enabled", true)) }
    val last = Store.getS(c, "lastNotif", "0").toLongOrNull() ?: 0L
    val replyable = Store.getB(c, "replyable", false)
    val errors = Store.logs(c).filter { !it.ok }.take(5)

    LazyColumn(Modifier.fillMaxSize(), contentPadding = pad, verticalArrangement = gap) {
        item {
            AppCard {
                Title(tr("حالة الخدمة", "Service status"))
                SwitchRow(tr("تشغيل الأتمتة", "Automation enabled"), enabled) { enabled = it; Store.setB(c, "enabled", it) }
                Text(if (hasAccess(c)) tr("مراقبة الإشعارات: شغالة ✓", "Notification listener: running ✓")
                else tr("مراقبة الإشعارات: متوقفة", "Notification listener: off"),
                    color = if (hasAccess(c)) OkGreen else ErrRed)
                if (!hasAccess(c)) Button({ c.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }) {
                    Text(tr("تفعيل الصلاحية", "Grant access"))
                }
                Hint(tr("آخر إشعار إنستجرام وصل", "Last Instagram notification") + ": " + fmtDate(last))
                if (last > 0L) Text(if (replyable) tr("فيه خاصية الرد المباشر ✓", "Direct reply available ✓")
                else tr("بدون خاصية الرد المباشر — مش هينفع الرد عليه", "No direct reply — cannot be answered"),
                    color = if (replyable) OkGreen else ErrRed)
            }
        }
        item {
            AppCard {
                Title(tr("العمل في الخلفية والبطارية", "Background & battery"))
                Hint(tr("لو أندرويد بيقفل التطبيق، استثنيه من توفير البطارية.",
                    "If Android kills the app, exclude it from battery optimization."))
                Button({ c.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }) {
                    Text(tr("إعدادات البطارية", "Battery settings"))
                }
                OutlinedButton({
                    c.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + c.packageName)))
                }) { Text(tr("إعدادات التطبيق", "App settings")) }
            }
        }
        item {
            AppCard {
                Title(tr("آخر الأخطاء", "Recent errors"))
                if (errors.isEmpty()) Hint(tr("مفيش أخطاء.", "No errors."))
                errors.forEach { Text("${fmtDate(it.time)} — ${it.sender}: " + reasonText(it.error), color = ErrRed) }
            }
        }
    }
}

// ============================ About ============================
@Composable
fun AboutScreen() {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = pad, verticalArrangement = gap) {
        item {
            AppCard {
                Text("Replix", fontSize = 26.sp, fontWeight = FontWeight.Bold)
                Hint("Smart Auto Reply Assistant — v1.0")
                Text(tr("تطبيق مجاني بالكامل، من غير إعلانات أو اشتراكات.", "Completely free, no ads and no subscriptions."))
            }
        }
        item {
            AppCard {
                Title(tr("حدود مهمة", "Important limits"))
                Text(tr("Replix بيرد من خلال إشعارات إنستجرام. مش كل الرسائل (صور، وسائط، بعض المحادثات) بيكون ليها زرار رد في الإشعار، ودي مش هينفع يترد عليها.",
                    "Replix replies through Instagram notifications. Some messages (media, some chats) have no reply button in the notification and cannot be answered."))
                Text(tr("لو إنستجرام غيّر شكل الإشعارات، ممكن الأمر يحتاج تحديث.", "If Instagram changes its notifications, an update may be needed."))
                Text(tr("الرد الكتير جدًا ممكن يخلّي إنستجرام يقيّد الحساب، فاستخدم تأخير ومهلة معقولين.",
                    "Replying very often may get your account restricted, so use sensible delays."))
            }
        }
    }
}
