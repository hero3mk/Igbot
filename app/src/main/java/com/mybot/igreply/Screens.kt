package com.mybot.igreply

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat

private val pad = PaddingValues(start = Geo.M, end = Geo.M, top = 14.dp, bottom = 96.dp)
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
                        if (Store.getB(c, "aiOn", false)) {
                            Text(tr("مفيش قاعدة مطابقة — الذكاء الاصطناعي هو اللي هيرد.", "No rule matches — the AI will reply."), color = OkGreen)
                        } else {
                            Text(tr("مفيش قاعدة هتشتغل — البوت مش هيرد.", "No rule will fire — the bot will not reply."), color = ErrRed)
                        }
                    } else {
                        val first = fired.first()
                        Text(tr("القاعدة اللي هتشتغل: ", "Rule that will fire: ") +
                            first.name.ifBlank { first.keywords }, fontWeight = FontWeight.Bold, color = OkGreen)
                        Engine.buildReplies(c, first, sender).forEach { Text("→ $it") }
                        if (fired.size > 1) Hint(
                            Loc.f("⚠ تعارض: %1 قواعد مطابقة، الأولى بس هي اللي بترد.",
                                "⚠ Conflict: %1 rules match; only the first one replies.", fired.size)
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
    var searching by remember { mutableStateOf(false) }
    var all by remember { mutableStateOf(Store.logs(c)) }
    val shown = all.filter {
        (!onlyFail || !it.ok) && (q.isBlank() || it.sender.contains(q, true) ||
            it.incoming.contains(q, true) || it.reply.contains(q, true) || it.rule.contains(q, true))
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp, 6.dp, 12.dp, 12.dp)) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Pill(tr("الكل", "All"), !onlyFail) { onlyFail = false }
                Pill(tr("الفاشلة", "Failed"), onlyFail) { onlyFail = true }
                Spacer(Modifier.weight(1f))
                Text("🔍", Modifier.clickable { searching = !searching }.padding(8.dp), fontSize = 18.sp)
                TextButton({ Store.clearLogs(c); all = emptyList() }) { Text(tr("حذف السجل", "Clear")) }
            }
        }
        if (searching) item {
            OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth().padding(bottom = 6.dp), singleLine = true,
                label = { Text(tr("بحث", "Search")) })
        }
        if (shown.isEmpty()) item { Hint(tr("السجل فاضي.", "History is empty.")) }
        items(shown) { e ->
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.Top) {
                Box(
                    Modifier.size(42.dp).clip(CircleShape).background(MaterialTheme.colorScheme.outline),
                    contentAlignment = Alignment.Center
                ) { Text(e.sender.take(1).uppercase(), fontWeight = FontWeight.Bold, fontSize = 18.sp) }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(e.sender, Modifier.weight(1f), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(fmtClock(e.time), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(e.incoming, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("🤖 " + e.reply.replace("\n", " "), maxLines = 1, overflow = TextOverflow.Ellipsis,
                        color = if (e.ok) MaterialTheme.colorScheme.onSurface else ErrRed)
                    Hint(e.rule)
                    if (!e.ok) Text("✗ " + reasonText(e.error), color = ErrRed, fontSize = 11.sp)
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)))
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
                    Text((r?.name?.ifBlank { r.keywords } ?: (if (id == "ai") "AI" else "?")) + ": $n")
                }
            }
        }
    }
}

// ============================ Settings ============================
@Composable
fun SettingsScreen(c: Context, go: (Int) -> Unit) {
    var ind by remember { mutableStateOf(Store.getB(c, "replyInd", true)) }
    var grp by remember { mutableStateOf(Store.getB(c, "replyGrp", true)) }
    var ign by remember { mutableStateOf(Store.getS(c, "ignoredGlobal", "")) }
    var confirm by remember { mutableStateOf(false) }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = pad, verticalArrangement = gap) {
        item {
            AppCard {
                Title(tr("اللغة", "Language"))
                Hint(tr("البرنامج بيمشي على لغة الموبايل. لو حابب تغيّرها اختار من هنا، والاختيار هيفضل محفوظ.",
                    "The app follows the phone's language. Pick one here to keep it instead."))
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { Loc.pick(c, "") }
                        .padding(vertical = 9.dp, horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("📱", fontSize = 16.sp)
                    Spacer(Modifier.width(10.dp))
                    Text(tr("حسب لغة الموبايل", "Follow the phone"), Modifier.weight(1f), fontSize = 13.sp)
                    if (!Loc.pinned) Text("✓", color = MaterialTheme.colorScheme.primary)
                }
                Loc.ALL.chunked(2).forEach { pair ->
                    Row(Modifier.fillMaxWidth()) {
                        pair.forEach { l ->
                            Row(
                                Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                                    .clickable { Loc.pick(c, l.code) }
                                    .padding(vertical = 9.dp, horizontal = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(l.flag, fontSize = 16.sp)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    l.native, Modifier.weight(1f), maxLines = 1, fontSize = 13.sp,
                                    color = if (Loc.current == l.code) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurface
                                )
                                if (Loc.current == l.code) Text("✓", color = MaterialTheme.colorScheme.primary)
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
        item {
            AppCard {
                Title(tr("المظهر", "Appearance"))
                val pal = Palettes.getOrElse(Look.themeId) { Palettes[0] }
                val modeWord = when (Look.mode) { 0 -> tr("داكن", "Dark"); 1 -> tr("فاتح", "Light"); else -> tr("حسب النظام", "System") }
                Text(tr(pal.ar, pal.en) + " · " + modeWord)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Pill(tr("داكن", "Dark"), Look.mode == 0) { Look.mode = 0; Look.save(c) }
                    Pill(tr("فاتح", "Light"), Look.mode == 1) { Look.mode = 1; Look.save(c) }
                    Pill(tr("حسب النظام", "System"), Look.mode == 2) { Look.mode = 2; Look.save(c) }
                }
                OutlinedButton({ go(14) }) { Text(tr("كل الثيمات والأشكال 🎨", "All themes and styles 🎨")) }
            }
        }
        item {
            AppCard {
                Title(tr("الرد التلقائي", "Auto reply"))
                SwitchRow(tr("تشغيل Replix", "Replix enabled"), Ui.masterOn) { Ui.masterOn = it; Store.setB(c, "enabled", it) }
                SwitchRow(tr("الرد في المحادثات الفردية", "Reply in individual chats"), ind) { ind = it; Store.setB(c, "replyInd", it) }
                SwitchRow(tr("الرد في المجموعات", "Reply in groups"), grp) { grp = it; Store.setB(c, "replyGrp", it) }
                Hint(tr("الإعدادين دول بيتطبقوا على كل القواعد.", "These two switches apply to every rule."))
                OutlinedTextField(ign, { ign = it; Store.setS(c, "ignoredGlobal", it) }, Modifier.fillMaxWidth(),
                    label = { Text(tr("أشخاص مستثنين من كل القواعد", "Contacts ignored by all rules")) })
                Hint(tr("افصل الأسماء بفاصلة.", "Separate names with commas."))
                var gh by remember { mutableStateOf(Store.getB(c, "groupHint", false)) }
                SwitchRow(tr("رد توضيحي في الجروبات الكبيرة", "Explain itself in big groups"), gh) {
                    gh = it; Store.setB(c, "groupHint", it)
                }
                Hint(tr("لما إنستجرام يبعت عدد الرسايل بس من غير نص، البوت يرد مرة كل 6 ساعات يقول للناس يكتبوا في الخاص.",
                    "When Instagram only sends a message count, the bot says once every 6 hours to use a direct message."))
            }
        }
        item {
            AppCard {
                Title(tr("السكون والهدوء", "Quiet and snooze"))
                var qOn by remember { mutableStateOf(Store.getB(c, "quietOn", false)) }
                var qFrom by remember { mutableStateOf(fmtTime(Store.getI(c, "quietFrom", 23 * 60))) }
                var qTo by remember { mutableStateOf(fmtTime(Store.getI(c, "quietTo", 7 * 60))) }
                SwitchRow(tr("ساعات هدوء (مش بيرد فيها)", "Quiet hours (no replies)"), qOn) {
                    qOn = it; Store.setB(c, "quietOn", it)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(qFrom, {
                        qFrom = it
                        parseTime(it)?.let { m -> Store.setI(c, "quietFrom", m) }
                    }, Modifier.weight(1f), label = { Text(tr("من", "From")) }, singleLine = true)
                    OutlinedTextField(qTo, {
                        qTo = it
                        parseTime(it)?.let { m -> Store.setI(c, "quietTo", m) }
                    }, Modifier.weight(1f), label = { Text(tr("لـ", "To")) }, singleLine = true)
                }
                Hint(tr("اكتب الوقت كده 23:00. لو من > لـ يبقى عبر نص الليل.", "Write the time like 23:00. From later than to means it crosses midnight."))
            }
        }
        item {
            AppCard {
                Title(tr("سرعة الرد", "Reply speed"))
                val names = listOf(tr("سريع", "Fast") to 0, tr("عادي", "Normal") to 1, tr("هادي", "Relaxed") to 2)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    names.forEach { (label, id) ->
                        Pill(label, Store.getI(c, "speed", 1) == id) { Store.setI(c, "speed", id) }
                    }
                }
                Hint(tr("سريع بيقصر مدة الانتظار اللي في القواعد للنص، وهادي بيضاعفها.", "Fast halves the delay set in your rules, relaxed doubles it."))
            }
        }
        item {
            AppCard {
                Title(tr("محادثات مكتومة", "Muted chats"))
                var mute by remember { mutableStateOf(Store.getS(c, "muteChats", "")) }
                OutlinedTextField(mute, { mute = it; Store.setS(c, "muteChats", it) }, Modifier.fillMaxWidth(),
                    label = { Text(tr("أسماء مش بيرد عليها خالص", "Names never answered")) })
                Hint(tr("افصل بينهم بفاصلة. يشتغل على اسم الشخص أو اسم الجروب.", "Separate with commas. Works on a person name or a group name."))
            }
        }
        item {
            AppCard {
                Title(tr("حسابات المطور", "Developer handles"))
                var ig by remember { mutableStateOf(Store.getS(c, "devIg", "uv.rs")) }
                var tt by remember { mutableStateOf(Store.getS(c, "devTt", ig)) }
                var dc by remember { mutableStateOf(Store.getS(c, "devDc", "okv_")) }
                OutlinedTextField(ig, { ig = it; Store.setS(c, "devIg", it) }, Modifier.fillMaxWidth(),
                    label = { Text(tr("إنستجرام", "Instagram")) }, singleLine = true)
                OutlinedTextField(tt, { tt = it; Store.setS(c, "devTt", it) }, Modifier.fillMaxWidth(),
                    label = { Text(tr("تيك توك", "TikTok")) }, singleLine = true)
                OutlinedTextField(dc, { dc = it; Store.setS(c, "devDc", it) }, Modifier.fillMaxWidth(),
                    label = { Text(tr("ديسكورد", "Discord")) }, singleLine = true)
                Hint(tr("دي الحسابات اللي بتظهر لما حد يبعت !dev. من غير @.", "These show when someone sends !dev. No @ needed."))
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
    val last = Store.getS(c, "lastNotif", "0").toLongOrNull() ?: 0L
    val replyable = Store.getB(c, "replyable", false)
    val errors = Store.logs(c).filter { !it.ok }.take(5)

    LazyColumn(Modifier.fillMaxSize(), contentPadding = pad, verticalArrangement = gap) {
        item {
            AppCard {
                Title(tr("حالة الخدمة", "Service status"))
                SwitchRow(tr("تشغيل الأتمتة", "Automation enabled"), Ui.masterOn) { Ui.masterOn = it; Store.setB(c, "enabled", it) }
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
    val c = androidx.compose.ui.platform.LocalContext.current
    LazyColumn(Modifier.fillMaxSize(), contentPadding = pad, verticalArrangement = gap) {
        item {
            AppCard {
                Text("Replix", fontSize = 26.sp, fontWeight = FontWeight.Bold)
                Hint("Smart Auto Reply Assistant — v2.5")
                Text(tr("تطبيق مجاني بالكامل، من غير إعلانات أو اشتراكات.", "Completely free, no ads and no subscriptions."))
            }
        }
        item {
            AppCard {
                Title(tr("👨‍💻 المطور", "👨‍💻 Developer"))
                val ig = Store.getS(c, "devIg", "uv.rs")
                val tt = Store.getS(c, "devTt", ig)
                val dc = Store.getS(c, "devDc", "okv_")
                Text(tr("إنستجرام: ", "Instagram: ") + "@$ig")
                Text(tr("تيك توك: ", "TikTok: ") + "@$tt")
                Text(tr("ديسكورد: ", "Discord: ") + dc)
                Hint(tr("تقدر تعدّل الحسابات من الإعدادات.", "You can edit these handles in Settings."))
            }
        }
        item {
            AppCard {
                Title(tr("حدود مهمة", "Important limits"))
                Text(tr("Replix بيرد من خلال إشعارات إنستجرام. مش كل الرسائل (صور، وسائط، بعض المحادثات والجروبات الكبيرة) بيكون ليها زرار رد في الإشعار، ودي مش هينفع يترد عليها.",
                    "Replix replies through Instagram notifications. Some messages (media, some chats and busy groups) have no reply button in the notification and cannot be answered."))
                Text(tr("الشاشة الرئيسية بتوريك آخر إشعار: جروب ولا خاص، وفيه زرار رد ولا لأ. لو الزرار مش موجود، المشكلة من إنستجرام مش من التطبيق.",
                    "The home screen shows the last notification: group or direct, and whether it had a reply button. If there is no button, the limit is Instagram's, not the app's."))
                Text(tr("لو إنستجرام غيّر شكل الإشعارات، ممكن الأمر يحتاج تحديث.", "If Instagram changes its notifications, an update may be needed."))
                Text(tr("الرد الكتير جدًا ممكن يخلّي إنستجرام يقيّد الحساب، فاستخدم تأخير ومهلة معقولين.",
                    "Replying very often may get your account restricted, so use sensible delays."))
            }
        }
    }
}


// ============================ Games ============================
/** Copy a command so it can be pasted straight into Instagram. */
private fun copyCmd(c: Context, cmd: String) {
    try {
        val cm = c.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        cm.setPrimaryClip(android.content.ClipData.newPlainText("Replix", cmd))
        android.widget.Toast.makeText(c, "📋 $cmd", android.widget.Toast.LENGTH_SHORT).show()
    } catch (e: Exception) { }
}

private data class GameRow(val icon: String, val ar: String, val en: String, val cmd: String)

@Composable
private fun GameSection(c: Context, title: String, rows: List<GameRow>) {
    Column(Modifier.fillMaxWidth().padding(top = 16.dp)) {
        Text(title, fontSize = 10.sp, letterSpacing = 1.sp, color = D2.MUT)
        Spacer(Modifier.height(4.dp))
        rows.forEachIndexed { i, r ->
            val short = Short.of(r.cmd)
            Row(
                Modifier.fillMaxWidth().height(Geo.GAME_H).clickable { copyCmd(c, short) },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(r.icon, fontSize = 17.sp)
                Spacer(Modifier.width(12.dp))
                Text(
                    tr(r.ar, r.en), Modifier.weight(1f), fontSize = 13.sp, color = D2.INK,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                D2Chip(short, tint = D2.CY, mono = true)
            }
            if (i < rows.size - 1) Hair()
        }
    }
}

@Composable
fun GamesScreen(c: Context) {
    var on by remember { mutableStateOf(GameEngine.enabled(c)) }
    val solo = listOf(
        GameRow("🌙", "الراديو (قصة بأربع فصول)", "The Radio (four chapters)", "!story"),
        GameRow("🎯", "تخمين الرقم", "Number guess", "!guess"),
        GameRow("✊", "حجر ورقة مقص", "Rock paper scissors", "!rps"),
        GameRow("🧠", "معلومات عامة", "Trivia", "!trivia"),
        GameRow("🔤", "حروف مبعثرة", "Scrambled word", "!scramble"),
        GameRow("➗", "حساب سريع", "Quick math", "!math"),
        GameRow("🔗", "سلسلة كلمات", "Word chain", "!wordchain"),
        GameRow("⭕", "إكس أو", "Tic tac toe", "!xo"),
        GameRow("🪢", "المشنقة", "Hangman", "!hangman"),
        GameRow("🧩", "لغز", "Riddle", "!riddle"),
        GameRow("🔢", "أعلى أو أقل", "Higher or lower", "!hilo"),
        GameRow("🇪🇬", "الأعلام", "Flags", "!flags"),
        GameRow("🧠", "الذاكرة", "Memory", "!memory"),
        GameRow("🃏", "21", "Blackjack", "!bj"),
    )
    val group = listOf(
        GameRow("🕵️", "مافيا", "Mafia", "!mafia"),
        GameRow("🏁", "مسابقة جماعية", "Party quiz", "!party"),
        GameRow("🫣", "صراحة", "Truth", "!truth"),
        GameRow("😈", "جرأة", "Dare", "!dare"),
        GameRow("🤔", "تفضل إيه", "Would you rather", "!wyr"),
        GameRow("🎯", "اختار واحد", "Pick one", "!pick"),
        GameRow("📊", "تصويت الجروب", "Group poll", "!poll"),
        GameRow("💣", "قنبلة الحروف", "Letter bomb", "!bomb"),
        GameRow("⚔️", "تحدي لاعب على نقاط", "Challenge a player", "!challenge @name")
    )
    val quick = listOf(
        GameRow("🪙", "رمي عملة", "Coin flip", "!coin"),
        GameRow("🎲", "نرد", "Dice", "!dice"),
        GameRow("🔮", "كرة الحظ", "8 ball", "!8ball"),
        GameRow("💡", "معلومة", "Fact", "!fact")
    )
    val tools = listOf(
        GameRow("🧰", "كل الأدوات", "All tools", "!tools"),
        GameRow("🧮", "آلة حاسبة", "Calculator", "!calc 12*(3+4)"),
        GameRow("🎲", "رقم عشوائي", "Random number", "!random 1 100"),
        GameRow("🕐", "الوقت والتاريخ", "Time and date", "!time"),
        GameRow("🎂", "احسب عمرك", "Your age", "!age 2000-08-12"),
        GameRow("⚖️", "مؤشر الكتلة", "BMI", "!bmi 80 180"),
        GameRow("🔮", "برجك", "Your sign", "!zodiac 8 12"),
        GameRow("👨‍💻", "حسابات المطور", "Developer handles", "!dev")
    )
    val points = listOf(
        GameRow("📊", "نقاطي", "My points", "!score"),
        GameRow("👤", "ملفي ومستواي", "Profile and level", "!profile"),
        GameRow("🥇", "المتصدرين", "Leaderboard", "!top"),
        GameRow("🎁", "مكافأة اليوم", "Daily bonus", "!daily"),
        GameRow("👤", "سجّل يوزرك للمنشن", "Register your username", "!me your.username"),
        GameRow("🗓", "تحدي النهارده", "Today's challenge", "!quest"),
        GameRow("🛍", "متجر الألقاب", "Title shop", "!shop"),
        GameRow("📈", "إحصائياتي", "My stats", "!mystats"),
        GameRow("🎖", "الشارات", "Badges", "!badges")
    )
    val total = solo.size + group.size + quick.size + tools.size + points.size
    LazyColumn(Modifier.fillMaxSize(), contentPadding = pad) {
        item {
            Column(Modifier.fillMaxWidth()) {
                Text(tr("الألعاب", "Games"), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = D2.INK)
                Spacer(Modifier.height(2.dp))
                Text(
                    Loc.f("%1 لعبة", "%1 games", total),
                    fontSize = 30.sp, lineHeight = 38.sp, fontWeight = FontWeight.Bold, color = D2.INK
                )
                Spacer(Modifier.height(12.dp))
                Hair()
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("تشغيل الألعاب", "Enable games"), Modifier.weight(1f), fontSize = 13.sp, color = D2.INK2)
                    D2Toggle(on, { on = it; Store.setB(c, "gamesOn", it) })
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    tr("كل لعبة ليها نقاط ومستوى محفوظين على التليفون. دوس على الأمر عشان تنسخه وتبعته في الدايركت.",
                        "Every game keeps its points and level on this phone. Tap a command to copy it into the chat."),
                    fontSize = 11.sp, color = D2.MUT
                )
                Spacer(Modifier.height(10.dp))
                Hair()
            }
        }
        item { GameSection(c, tr("👤 فردي · العب لوحدك", "👤 Solo · play alone"), solo) }
        item { GameSection(c, tr("👥 جماعي · مع الجروب", "👥 Group · with the chat"), group) }
        item { GameSection(c, tr("🎲 سريع · أي وقت", "🎲 Quick · any time"), quick) }
        item { GameSection(c, tr("🧰 أدوات", "🧰 Tools"), tools) }
        item { GameSection(c, tr("🏆 نقاطك", "🏆 Your points"), points) }
        item {
            AppCard {
                Title(tr("أوامر مساعدة", "Help commands"))
                Text(cmd("!games") + "  •  " + cmd("!howto") + "  •  " + cmd("!game stop"))
                Hint(tr("شرح أي لعبة: اكتب ", "To learn a game: send ") + cmd("!h") + tr(" وبعدها اسم اللعبة.", " then the game name.") +
                    "\n" + tr("مثال: ", "Example: ") + cmd("!h") + " " + tr("المشنقة", "hangman"))
                Hint(tr("اسم كل لعبة مكتوب جنب الأمر بتاعها في القوايم اللي تحت.",
                    "Each game's name is written next to its command in the lists below."))
            }
        }
    }
}

// ============================ Appearance ============================
@Composable
private fun Swatch(c: Context, p: Palette, on: Boolean) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable {
            Look.themeId = Palettes.indexOf(p); Look.save(c)
        }.padding(4.dp)
    ) {
        Box(
            Modifier.size(44.dp).clip(CircleShape)
                .background(Brush.linearGradient(listOf(p.primary, p.accent)))
                .then(if (on) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
        )
        Text(tr(p.ar, p.en), fontSize = 10.sp, maxLines = 1, modifier = Modifier.padding(top = 3.dp))
    }
}

@Composable
fun AppearanceScreen(c: Context) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = pad, verticalArrangement = gap) {
        item {
            AppCard {
                Title(tr("الوضع", "Mode"))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Pill(tr("داكن", "Dark"), Look.mode == 0) { Look.mode = 0; Look.save(c) }
                    Pill(tr("فاتح", "Light"), Look.mode == 1) { Look.mode = 1; Look.save(c) }
                    Pill(tr("حسب النظام", "System"), Look.mode == 2) { Look.mode = 2; Look.save(c) }
                }
                Hint(tr("«حسب النظام» يتبع إعداد الموبايل.", "System follows the phone setting."))
            }
        }
        item {
            AppCard {
                Title(tr("الثيم", "Theme"))
                Palettes.chunked(5).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        row.forEach { p -> Swatch(c, p, Look.themeId == Palettes.indexOf(p)) }
                    }
                }
                Hint(tr("كل ثيم بيغيّر ألوان التطبيق كلها.", "Each theme recolours the whole app."))
            }
        }
        item {
            AppCard {
                Title(tr("شكل الكروت", "Card style"))
                val names = listOf(tr("ناعم", "Soft") to 0, tr("حاد", "Sharp") to 1, tr("دائري", "Round") to 2, tr("ممتلئ", "Filled") to 3)
                names.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        pair.forEach { (label, id) -> Pill(label, Look.cardStyle == id) { Look.cardStyle = id; Look.save(c) } }
                    }
                }
            }
        }
        item {
            AppCard {
                Title(tr("حجم الخط", "Text size"))
                val names = listOf(tr("صغير", "Small") to 0, tr("عادي", "Normal") to 1, tr("كبير", "Large") to 2, tr("أكبر", "Largest") to 3)
                names.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        pair.forEach { (label, id) -> Pill(label, Look.fontScale == id) { Look.fontScale = id; Look.save(c) } }
                    }
                }
            }
        }
        item {
            AppCard {
                Title(tr("الحركة", "Motion"))
                SwitchRow(tr("أنيميشن وحركة", "Animations"), Look.anim) { Look.anim = it; Look.save(c) }
                SwitchRow(tr("أجواء الشتاء والكريسماس ❄️🎄", "Winter and Christmas mood ❄️🎄"), Ui.winter) { Ui.winter = it; Store.setB(c, "winter", it) }
                Hint(tr("لو التطبيق تقيل على موبايلك، اقفل الأنيميشن.", "If the app feels heavy on your phone, turn animations off."))
            }
        }
        item {
            AppCard {
                Title(tr("معاينة", "Preview"))
                Text(tr("كده شكل الكروت والأزرار", "This is how cards and buttons look"))
                Hint(tr("جرب الألعاب وابدأ لعبة", "Try the games and start one"))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Pill(tr("زرار", "Button"), true) { }
                    Pill(tr("تاني", "Another"), false) { }
                }
            }
        }
    }
}
