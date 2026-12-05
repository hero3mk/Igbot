package com.mybot.igreply

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.UUID

// ======================= CSV rule importer =======================
object Importer {

    fun parseCsv(text0: String): List<List<String>> {
        val text = text0.removePrefix("\uFEFF")
        val rows = ArrayList<List<String>>()
        var row = ArrayList<String>()
        val sb = StringBuilder()
        var inQ = false
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            if (inQ) {
                if (ch == '"') {
                    if (i + 1 < text.length && text[i + 1] == '"') { sb.append('"'); i++ } else inQ = false
                } else sb.append(ch)
            } else {
                if (ch == '"') inQ = true
                else if (ch == ',') { row.add(sb.toString()); sb.setLength(0) }
                else if (ch == '\n') { row.add(sb.toString()); sb.setLength(0); rows.add(row); row = ArrayList() }
                else if (ch != '\r') sb.append(ch)
            }
            i++
        }
        if (sb.isNotEmpty() || row.isNotEmpty()) { row.add(sb.toString()); rows.add(row) }
        return rows
    }

    fun fromCsv(text: String): List<Rule> {
        val rows = parseCsv(text)
        var hi = 0
        if (rows.isNotEmpty() && rows[0].size == 1 && rows[0][0].startsWith("sep=")) hi = 1
        if (rows.size <= hi) return emptyList()
        val ix = HashMap<String, Int>()
        rows[hi].forEachIndexed { i, h -> ix[h.trim()] = i }
        if (!ix.containsKey("received_message") || !ix.containsKey("reply_message")) return emptyList()

        val out = ArrayList<Rule>()
        for (ri in hi + 1 until rows.size) {
            val r = rows[ri]
            if (r.all { it.isBlank() }) continue
            fun g(k: String): String {
                val i = ix[k] ?: return ""
                return if (i < r.size) r[i] else ""
            }
            fun n(k: String): Int? = g(k).trim().toIntOrNull()

            val pm = g("pattern_matching").trim()
            val kws = g("received_message").split("//").map { it.trim() }.filter { it.isNotEmpty() }
            var mt = when (pm) { "normal" -> 4; "expert" -> 5; "welcome" -> 6; else -> 2 }
            if (mt == 2) {
                if (kws.size == 1 && kws[0] == "*") mt = 0
                else if (kws.any { it.contains("*") }) mt = 4
            }
            val mode = when (g("multiple_replies").trim()) { "all" -> 1; "random" -> 2; else -> 0 }
            var replies = g("reply_message").replace("\\n", "\n").split("<#>").filter { it.isNotBlank() }
            if (replies.isEmpty()) replies = listOf("")

            val minD = n("reply_delay") ?: 0
            val maxD = n("reply_delay_max") ?: minD
            val unit = when (g("pause_type").trim()) { "minutes" -> 60; "hours" -> 3600; "days" -> 86400; else -> 1 }
            val pauseSec = (n("pause_value") ?: 0) * unit
            val prev = n("prev_rule_timeout")
            val prob = n("probability")
            val rec = when (g("recipients").trim()) { "b" -> 2; "g" -> 1; else -> 0 }
            val gt = g("go_to_rule").trim()
            val idRaw = g("_id").trim()
            val name = when {
                g("label").isNotBlank() -> g("label").trim()
                mt == 6 -> "Welcome"
                else -> (kws.firstOrNull() ?: "").take(40)
            }

            out.add(Rule(
                id = if (idRaw.isEmpty()) UUID.randomUUID().toString() else "ar$idRaw",
                name = name,
                enabled = g("disabled").trim() != "1",
                matchType = mt,
                keywords = if (mt == 0 || mt == 6) "" else kws.joinToString("\n"),
                ignoreCase = true,
                replies = replies,
                replyMode = mode,
                minDelay = minD,
                maxDelay = maxOf(minD, maxD),
                cancelOthers = g("cancel_delays").trim() == "1",
                recipients = rec,
                specific = g("contacts").replace("//", ","),
                ignored = g("ignored_contacts").replace("//", ","),
                useProb = prob != null && prob in 1..99,
                prob = prob ?: 100,
                needScreenOff = g("req_screen_off").trim() == "1",
                needCharging = g("req_charging").trim() == "1",
                needSilent = g("req_silent").trim() == "1",
                needDnd = g("req_do_not_disturb").trim() == "1",
                needCar = g("req_car_mode").trim() == "1",
                afterRule = prev != null && prev > 0,
                afterSec = if (prev != null && prev > 0) prev else 60,
                pauseOn = pauseSec > 0,
                pauseSec = if (pauseSec > 0) pauseSec else 3600,
                gotoRule = if (gt.isEmpty()) "" else "ar$gt"
            ))
        }
        return out
    }
}

// ======================= Rules list (compact, with search) =======================
@Composable
fun RulesListScreen(c: Context, tick: Int, onHistory: () -> Unit) {
    var rules by remember { mutableStateOf(Store.rules(c)) }
    var q by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<Rule?>(null) }
    var toDelete by remember { mutableStateOf<Rule?>(null) }
    var ind by remember { mutableStateOf(Store.getB(c, "replyInd", true)) }
    var grp by remember { mutableStateOf(Store.getB(c, "replyGrp", true)) }
    val byId = remember(rules) { rules.associateBy { it.id } }
    val today = remember(tick, rules) { Store.lastDays(c, "ok_", 1)[0] }

    fun save(l: List<Rule>) { rules = l; Store.saveRules(c, l) }
    fun move(id: String, d: Int) {
        val i = rules.indexOfFirst { it.id == id }
        val j = i + d
        if (i >= 0 && j in rules.indices) {
            val m = rules.toMutableList()
            val t = m[i]; m[i] = m[j]; m[j] = t
            save(m)
        }
    }

    val shown = if (q.isBlank()) rules else rules.filter { r ->
        r.name.contains(q, true) || r.keywords.contains(q, true) || r.replies.any { it.contains(q, true) }
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(12.dp, 8.dp, 12.dp, 96.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Pill(tr("👤 أفراد", "👤 Individuals"), ind) { ind = !ind; Store.setB(c, "replyInd", ind) }
                    Pill(tr("👥 مجموعات", "👥 Groups"), grp) { grp = !grp; Store.setB(c, "replyGrp", grp) }
                    Spacer(Modifier.weight(1f))
                    Text("${rules.size}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            item {
                val tplWelcome = Rule(name = tr("ترحيب", "Welcome"), matchType = 6, replies = listOf(tr("أهلاً! 👋 شكرًا على رسالتك، هرد عليك في أقرب وقت.", "Hi! 👋 Thanks for your message, I will reply soon.")))
                val tplGames = Rule(name = tr("الألعاب", "Games"), matchType = 1, keywords = "games, العاب, ألعاب, لعبة", replies = listOf(tr("ابعت !g عشان تشوف قايمة الألعاب 🎮", "Send !g to see the list of games 🎮")))
                val tplThanks = Rule(name = tr("شكرًا", "Thanks"), matchType = 1, keywords = "thanks, thank you, شكرا, شكراً", replies = listOf(tr("العفو! 😊", "You are welcome! 😊"), tr("تحت أمرك 🙌", "Anytime 🙌")), replyMode = 2)
                AppCard {
                    Title(tr("قوالب جاهزة", "Starter templates"))
                    Hint(tr("اضغط لإضافة قاعدة جاهزة تقدر تعدلها بعد كده.", "Tap to add a ready rule you can edit later."))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Pill("👋 " + tplWelcome.name, false) { save(rules + tplWelcome.copy(id = java.util.UUID.randomUUID().toString())) }
                        Pill("🎮 " + tplGames.name, false) { save(rules + tplGames.copy(id = java.util.UUID.randomUUID().toString())) }
                        Pill("🙏 " + tplThanks.name, false) { save(rules + tplThanks.copy(id = java.util.UUID.randomUUID().toString())) }
                    }
                }
            }
            item {
                OutlinedTextField(
                    q, { q = it }, Modifier.fillMaxWidth(), singleLine = true,
                    textStyle = TextStyle(fontSize = 13.sp),
                    label = { Text(tr("بحث في القواعد", "Search rules")) }
                )
            }
            if (rules.isEmpty()) item {
                Hint(tr("مفيش قواعد لسه. اضغط + أو استورد ملف من قسم النسخ الاحتياطي.",
                    "No rules yet. Tap + or import a file from the Backup section."))
            }
            items(shown, key = { it.id }) { r ->
                var menu by remember { mutableStateOf(false) }
                val border = if (r.enabled) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f) else ErrRed
                AppCard(borderColor = border) {
                    Row(Modifier.clickable { editing = r }, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Row {
                                Text(tr("استلام:", "Receive:"), modifier = Modifier.width(54.dp), fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold)
                                Text(
                                    if (r.matchType in 1..5) r.keywords.replace("\n", " // ") else matchName(r.matchType),
                                    maxLines = 1, overflow = TextOverflow.Ellipsis
                                )
                            }
                            Box(Modifier.fillMaxWidth().padding(vertical = 3.dp).height(1.dp)
                                .background(MaterialTheme.colorScheme.outline))
                            Row {
                                Text(tr("إرسال:", "Send:"), modifier = Modifier.width(54.dp), fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold)
                                Text(
                                    r.replies.firstOrNull { it.isNotBlank() }.orEmpty(),
                                    maxLines = 2, overflow = TextOverflow.Ellipsis
                                )
                            }
                            val target = if (r.gotoRule.isNotEmpty()) byId[r.gotoRule] else null
                            if (r.afterRule || target != null) {
                                Hint(
                                    (if (r.afterRule) tr("بعد قاعدة خلال ${r.afterSec}ث", "after a rule within ${r.afterSec}s") + "  " else "") +
                                        (if (target != null) "→ " + target.name.ifBlank { target.keywords.take(24) } else "")
                                )
                            }
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                Modifier.size(24.dp).clip(CircleShape)
                                    .background(if (r.enabled) MaterialTheme.colorScheme.onSurface else ErrRed)
                                    .clickable { save(rules.map { if (it.id == r.id) it.copy(enabled = !r.enabled) else it }) },
                                contentAlignment = Alignment.Center
                            ) { if (!r.enabled) Text("−", color = Color.White, fontSize = 16.sp) }
                            if (q.isBlank()) {
                                Row {
                                    Text("▲", Modifier.clickable { move(r.id, -1) }.padding(horizontal = 7.dp, vertical = 4.dp), fontSize = 12.sp)
                                    Text("▼", Modifier.clickable { move(r.id, 1) }.padding(horizontal = 7.dp, vertical = 4.dp), fontSize = 12.sp)
                                }
                            }
                            Box {
                                Text("⋮", Modifier.clickable { menu = true }.padding(horizontal = 12.dp, vertical = 2.dp), fontSize = 16.sp)
                                DropdownMenu(menu, { menu = false }) {
                                    DropdownMenuItem(
                                        text = { Text(tr("نسخ", "Copy")) },
                                        onClick = {
                                            menu = false
                                            save(rules + r.copy(id = UUID.randomUUID().toString(), name = r.name + " (2)", gotoRule = ""))
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(tr("حذف", "Delete")) },
                                        onClick = { menu = false; toDelete = r }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Row(
            Modifier.align(Alignment.BottomCenter).padding(bottom = 18.dp).clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(50))
                .clickable(onClick = onHistory).padding(horizontal = 18.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("●", color = OkGreen, fontSize = 12.sp)
            Spacer(Modifier.width(6.dp))
            Text("$today", fontWeight = FontWeight.Bold)
        }
        FloatingActionButton(
            onClick = { editing = Rule() },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp)
        ) { Text("+", fontSize = 26.sp) }
    }

    editing?.let { ed ->
        RuleEditor(ed, onDismiss = { editing = null }, onSave = { n ->
            save(if (rules.any { x -> x.id == n.id }) rules.map { x -> if (x.id == n.id) n else x } else rules + n)
            editing = null
        })
    }

    toDelete?.let { del ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text(tr("حذف القاعدة؟", "Delete this rule?")) },
            text = { Text(del.name.ifBlank { del.keywords.take(40) }) },
            confirmButton = {
                TextButton({ save(rules.filter { it.id != del.id }); toDelete = null }) { Text(tr("حذف", "Delete")) }
            },
            dismissButton = { TextButton({ toDelete = null }) { Text(tr("إلغاء", "Cancel")) } }
        )
    }
}

// ======================= Backup & import screen =======================
@Composable
fun BackupScreen(c: Context) {
    var pendingRules by remember { mutableStateOf<List<Rule>?>(null) }
    var pendingRepl by remember { mutableStateOf<List<Replacement>>(emptyList()) }
    var msg by remember { mutableStateOf("") }
    val isAr = LocalLang.current == "ar"
    val errBad = tr("الملف مش بصيغة مدعومة أو فاضي.", "The file is empty or in an unsupported format.")
    val okSaved = tr("تم حفظ النسخة الاحتياطية ✓", "Backup saved ✓")
    val failed = tr("حصل خطأ.", "Something went wrong.")

    fun readText(uri: Uri): String? = try {
        c.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
    } catch (e: Exception) { null }

    val pickCsv = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            val t = readText(uri)
            val rules = if (t == null) emptyList() else Importer.fromCsv(t)
            if (rules.isEmpty()) msg = errBad else { pendingRules = rules; pendingRepl = emptyList(); msg = "" }
        }
    }
    val pickJson = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            val t = readText(uri)
            val b = if (t == null) null else Store.parseBackup(t)
            if (b == null || b.first.isEmpty()) msg = errBad else { pendingRules = b.first; pendingRepl = b.second; msg = "" }
        }
    }
    val saveJson = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri != null) {
            msg = try {
                c.contentResolver.openOutputStream(uri)?.use { it.write(Store.exportJson(c).toByteArray(Charsets.UTF_8)) }
                okSaved
            } catch (e: Exception) { failed }
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        AppCard {
            Title(tr("استيراد من ملف CSV", "Import from a CSV file"))
            Hint(tr("اختار ملف CSV فيه عمودين: الرسالة الواصلة والرد. بيتحول لقواعد Replix، ولو فيه أعمدة زيادة زي الشروط أو التأخير أو " + cmd("Go to") + " بتتقرا هي كمان.",
                "Pick a CSV with a received_message column and a reply_message column. It becomes Replix rules, including multiple replies, conditions and Go to links."))
            Button({ pickCsv.launch(arrayOf("*/*")) }) { Text(tr("اختيار ملف CSV", "Choose CSV file")) }
        }
        AppCard {
            Title(tr("نسخة احتياطية", "Backup"))
            Hint(tr("بتحفظ كل القواعد والاستبدالات في ملف JSON على جهازك.", "Saves all rules and replacements to a JSON file on your device."))
            Button({ saveJson.launch("replix-backup.json") }) { Text(tr("حفظ نسخة احتياطية", "Save backup")) }
            OutlinedButton({ pickJson.launch(arrayOf("*/*")) }) { Text(tr("استعادة من نسخة احتياطية", "Restore from backup")) }
        }
        if (msg.isNotEmpty()) Text(msg, color = if (msg.endsWith("✓")) OkGreen else ErrRed)
    }

    pendingRules?.let { list ->
        val n = list.size
        fun apply(replace: Boolean) {
            Store.mergeRules(c, list, replace)
            if (pendingRepl.isNotEmpty() || replace) Store.mergeReplacements(c, pendingRepl, replace)
            msg = (if (isAr) "تم استيراد $n قاعدة ✓" else "Imported $n rules ✓")
            pendingRules = null
        }
        AlertDialog(
            onDismissRequest = { pendingRules = null },
            title = { Text(tr("استيراد $n قاعدة", "Import $n rules")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("موقوفة: ${list.count { !it.enabled }}  •  مرتبطة بـ Go to: ${list.count { it.gotoRule.isNotEmpty() }}  •  بشرط قاعدة سابقة: ${list.count { it.afterRule }}",
                        "Disabled: ${list.count { !it.enabled }}  •  Go to links: ${list.count { it.gotoRule.isNotEmpty() }}  •  After-rule conditions: ${list.count { it.afterRule }}"))
                    Hint(tr("إضافة/تحديث: بيضيف القواعد الجديدة وبيحدّث اللي ليها نفس الرقم. استبدال الكل: بيمسح قواعدك الحالية.",
                        "Add/update keeps your current rules and updates the ones with the same id. Replace all deletes your current rules."))
                    OutlinedButton({ apply(true) }) { Text(tr("استبدال كل القواعد", "Replace all rules")) }
                }
            },
            confirmButton = { TextButton({ apply(false) }) { Text(tr("إضافة / تحديث", "Add / update")) } },
            dismissButton = { TextButton({ pendingRules = null }) { Text(tr("إلغاء", "Cancel")) } }
        )
    }
}
