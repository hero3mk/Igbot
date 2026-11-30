package com.mybot.igreply

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.util.UUID

@Composable
fun RulesScreen(c: Context) {
    var rules by remember { mutableStateOf(Store.rules(c)) }
    var editing by remember { mutableStateOf<Rule?>(null) }

    fun save(l: List<Rule>) { rules = l; Store.saveRules(c, l) }
    fun move(i: Int, d: Int) {
        val j = i + d
        if (j in rules.indices) {
            val m = rules.toMutableList()
            val t = m[i]; m[i] = m[j]; m[j] = t
            save(m)
        }
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 90.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (rules.isEmpty()) item {
                Hint(tr("مفيش قواعد لسه. اضغط + لإنشاء أول قاعدة.", "No rules yet. Tap + to create your first rule."))
            } else item {
                Hint(tr("القواعد بتتفحص من فوق لتحت، وأول قاعدة مطابقة هي اللي بترد. استخدم ▲ ▼ للترتيب.",
                    "Rules are checked top to bottom; the first match replies. Use ▲ ▼ to reorder."))
            }
            itemsIndexed(rules, key = { _, r -> r.id }) { i, r ->
                var open by remember { mutableStateOf(false) }
                AppCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            r.name.ifBlank { tr("قاعدة", "Rule") + " ${i + 1}" },
                            Modifier.weight(1f), fontWeight = FontWeight.Bold
                        )
                        Switch(r.enabled, { v -> save(rules.map { if (it.id == r.id) it.copy(enabled = v) else it }) })
                    }
                    Hint(
                        tr("استلام", "Receive") + ": " + matchName(r.matchType) +
                            (if (r.matchType in 1..5) " — ${r.keywords}" else "")
                    )
                    Text(
                        tr("إرسال", "Send") + ": " + r.replies.firstOrNull { it.isNotBlank() }.orEmpty(),
                        Modifier.clickable { open = !open },
                        maxLines = if (open) 50 else 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row {
                        TextButton({ move(i, -1) }) { Text("▲") }
                        TextButton({ move(i, 1) }) { Text("▼") }
                        TextButton({ editing = r }) { Text(tr("تعديل", "Edit")) }
                        TextButton({ save(rules + r.copy(id = UUID.randomUUID().toString(), name = r.name + " (2)")) }) {
                            Text(tr("نسخ", "Copy"))
                        }
                        TextButton({ save(rules.filter { it.id != r.id }) }) { Text(tr("حذف", "Delete")) }
                    }
                }
            }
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
}

@Composable
fun RuleEditor(r: Rule, onDismiss: () -> Unit, onSave: (Rule) -> Unit) {
    val c = LocalContext.current
    var d by remember(r.id) { mutableStateOf(r) }
    var fromS by remember(r.id) { mutableStateOf(fmtTime(r.fromMin)) }
    var toS by remember(r.id) { mutableStateOf(fmtTime(r.toMin)) }
    val units = listOf(1, 60, 3600)
    val initUnit = when {
        r.pauseSec > 0 && r.pauseSec % 3600 == 0 -> 2
        r.pauseSec > 0 && r.pauseSec % 60 == 0 -> 1
        else -> 0
    }
    var pUnit by remember(r.id) { mutableStateOf(initUnit) }
    var pVal by remember(r.id) { mutableStateOf(r.pauseSec / units[initUnit]) }
    var err by remember { mutableStateOf("") }

    val msgKw = tr("اكتب كلمة مفتاحية واحدة على الأقل", "Enter at least one keyword")
    val msgRep = tr("اكتب ردًا واحدًا على الأقل", "Enter at least one reply")
    val msgTime = tr("الوقت لازم يكون بصيغة HH:mm", "Time must be in HH:mm format")

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize()) {
                Column(
                    Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(tr("محرر القاعدة", "Rule editor"), fontSize = 20.sp, fontWeight = FontWeight.Bold)

                    AppCard {
                        Title(tr("اسم القاعدة", "Rule name"))
                        OutlinedTextField(d.name, { d = d.copy(name = it) }, Modifier.fillMaxWidth(), singleLine = true)
                    }

                    AppCard {
                        Title(tr("الرسالة المستلمة", "Received message"))
                        (0..6).forEach { i -> RadioRow(matchName(i), d.matchType == i) { d = d.copy(matchType = i) } }
                        Hint(matchHelp(d.matchType))
                        if (d.matchType in 1..5) {
                            OutlinedTextField(
                                d.keywords, { d = d.copy(keywords = it) }, Modifier.fillMaxWidth(),
                                label = { Text(tr("الكلمات (بفاصلة أو سطر جديد)", "Keywords (comma or new line)")) }
                            )
                            SwitchRow(tr("تجاهل حالة الأحرف", "Ignore case"), d.ignoreCase) { d = d.copy(ignoreCase = it) }
                        }
                    }

                    AppCard {
                        Title(tr("الرد التلقائي", "Automatic reply"))
                        d.replies.forEachIndexed { i, s ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    s,
                                    { v -> d = d.copy(replies = d.replies.toMutableList().also { it[i] = v }) },
                                    Modifier.weight(1f),
                                    label = { Text(tr("الرد", "Reply") + " ${i + 1}") }
                                )
                                if (d.replies.size > 1) TextButton({
                                    d = d.copy(replies = d.replies.filterIndexed { j, _ -> j != i })
                                }) { Text("✕") }
                            }
                        }
                        TextButton({ d = d.copy(replies = d.replies + "") }) { Text("+ " + tr("إضافة رد", "Add reply")) }
                        Hint(tr("استخدم %name% لإدراج اسم المرسل.", "Use %name% to insert the sender name."))
                        Title(tr("وضع الردود المتعددة", "Multiple replies"))
                        listOf(
                            tr("1: رد واحد", "1: first reply only"),
                            tr("All: كل الردود", "All: send every reply"),
                            tr("Random: رد عشوائي", "Random: one at random")
                        ).forEachIndexed { i, n -> RadioRow(n, d.replyMode == i) { d = d.copy(replyMode = i) } }
                        Hint(tr("معاينة", "Preview") + ": " + Engine.preview(c, d))
                    }

                    AppCard {
                        Title(tr("التأخير (بالثواني)", "Delay (seconds)"))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            NumField(tr("الأدنى", "Min"), d.minDelay, Modifier.weight(1f)) { d = d.copy(minDelay = it) }
                            NumField(tr("الأقصى", "Max"), d.maxDelay, Modifier.weight(1f)) { d = d.copy(maxDelay = it) }
                        }
                        Hint(tr("لو الأقصى أكبر من الأدنى، التأخير بيكون عشوائي بينهم.", "If Max is larger than Min, the delay is random in between."))
                        SwitchRow(
                            tr("إلغاء الردود المؤجلة الأخرى لنفس الشخص", "Cancel other pending replies for the same contact"),
                            d.cancelOthers
                        ) { d = d.copy(cancelOthers = it) }
                    }

                    AppCard {
                        Title(tr("المستلمون", "Recipients"))
                        listOf(tr("أفراد", "Individuals"), tr("مجموعات", "Groups"), tr("الاتنين", "Both"))
                            .forEachIndexed { i, n -> RadioRow(n, d.recipients == i) { d = d.copy(recipients = i) } }
                        OutlinedTextField(
                            d.specific, { d = d.copy(specific = it) }, Modifier.fillMaxWidth(),
                            label = { Text(tr("أشخاص محددين فقط (فاضي = الكل)", "Specific contacts only (empty = everyone)")) }
                        )
                        OutlinedTextField(
                            d.ignored, { d = d.copy(ignored = it) }, Modifier.fillMaxWidth(),
                            label = { Text(tr("أشخاص مستثنين", "Ignored contacts")) }
                        )
                        Hint(tr("افصل الأسماء بفاصلة.", "Separate names with commas."))
                    }

                    AppCard {
                        Title(tr("الشروط", "Conditions"))
                        SwitchRow(tr("أوقات وأيام محددة", "Specific times and days"), d.useTime) { d = d.copy(useTime = it) }
                        if (d.useTime) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(fromS, { fromS = it }, Modifier.weight(1f), singleLine = true,
                                    label = { Text(tr("من (HH:mm)", "From (HH:mm)")) })
                                OutlinedTextField(toS, { toS = it }, Modifier.weight(1f), singleLine = true,
                                    label = { Text(tr("إلى (HH:mm)", "To (HH:mm)")) })
                            }
                            val names = listOf(
                                tr("أحد", "Sun"), tr("اثنين", "Mon"), tr("ثلاثاء", "Tue"), tr("أربعاء", "Wed"),
                                tr("خميس", "Thu"), tr("جمعة", "Fri"), tr("سبت", "Sat")
                            )
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                names.forEachIndexed { i, n ->
                                    val day = (i + 1).toString()
                                    val on = Engine.split(d.days).contains(day)
                                    val toggle = {
                                        val s = Engine.split(d.days).toMutableList()
                                        if (on) s.remove(day) else s.add(day)
                                        d = d.copy(days = s.joinToString(","))
                                    }
                                    if (on) Button(onClick = toggle) { Text(n) } else OutlinedButton(onClick = toggle) { Text(n) }
                                }
                            }
                        }
                        SwitchRow(tr("بنسبة احتمال", "With a probability"), d.useProb) { d = d.copy(useProb = it) }
                        if (d.useProb) {
                            Text("${d.prob}%")
                            Slider(d.prob.toFloat(), { d = d.copy(prob = it.toInt()) }, valueRange = 0f..100f)
                        }
                        SwitchRow(tr("بس لو اشتغلت قاعدة قبلها خلال X ثانية", "Only if a rule fired in the last X seconds"), d.afterRule) { d = d.copy(afterRule = it) }
                        if (d.afterRule) NumField(tr("الثواني", "Seconds"), d.afterSec) { d = d.copy(afterSec = it) }
                        SwitchRow(tr("بس والشاشة مقفولة", "Only when the screen is off"), d.needScreenOff) { d = d.copy(needScreenOff = it) }
                        SwitchRow(tr("بس والجهاز على الشاحن", "Only while charging"), d.needCharging) { d = d.copy(needCharging = it) }
                        SwitchRow(tr("بس والهاتف صامت", "Only when the phone is silent"), d.needSilent) { d = d.copy(needSilent = it) }
                        SwitchRow(tr("بس مع عدم الإزعاج", "Only with Do Not Disturb on"), d.needDnd) { d = d.copy(needDnd = it) }
                        SwitchRow(tr("بس في وضع السيارة", "Only in car mode"), d.needCar) { d = d.copy(needCar = it) }
                    }

                    AppCard {
                        Title(tr("إيقاف القاعدة مؤقتًا بعد الرد", "Pause rule after replying"))
                        Hint(tr("بعد ما ترد على شخص، القاعدة تقف معاه المدة دي.", "After replying to a contact, the rule pauses for that contact."))
                        SwitchRow(tr("تفعيل", "Enable"), d.pauseOn) { d = d.copy(pauseOn = it) }
                        if (d.pauseOn) {
                            NumField(tr("المدة", "Duration"), pVal) { pVal = it }
                            listOf(tr("ثواني", "Seconds"), tr("دقائق", "Minutes"), tr("ساعات", "Hours"))
                                .forEachIndexed { i, n -> RadioRow(n, pUnit == i) { pUnit = i } }
                        }
                    }

                    if (err.isNotEmpty()) Text(err, color = ErrRed)
                }

                Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onDismiss, Modifier.weight(1f)) { Text(tr("إلغاء", "Cancel")) }
                    Button({
                        val from = parseTime(fromS)
                        val to = parseTime(toS)
                        if (d.matchType in 1..5 && d.keywords.isBlank()) err = msgKw
                        else if (d.replies.none { it.isNotBlank() }) err = msgRep
                        else if (d.useTime && (from == null || to == null)) err = msgTime
                        else {
                            onSave(d.copy(
                                fromMin = from ?: d.fromMin, toMin = to ?: d.toMin,
                                maxDelay = maxOf(d.maxDelay, d.minDelay),
                                pauseSec = pVal * units[pUnit]
                            ))
                        }
                    }, Modifier.weight(1f)) { Text(tr("حفظ", "Save")) }
                }
            }
        }
    }
}
