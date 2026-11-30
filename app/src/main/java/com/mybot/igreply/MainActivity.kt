package com.mybot.igreply

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat

class MainActivity : ComponentActivity() {
    private var resumeTick by mutableIntStateOf(0)

    override fun onResume() { super.onResume(); resumeTick++ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MaterialTheme { Surface(Modifier.fillMaxSize()) { Screen(this, resumeTick) } }
            }
        }
    }
}

private fun hasAccess(c: Context) =
    NotificationManagerCompat.getEnabledListenerPackages(c).contains(c.packageName)

@Composable
fun Screen(c: Context, tick: Int) {
    var enabled by remember { mutableStateOf(Store.enabled(c)) }
    var rules by remember { mutableStateOf(Store.rules(c)) }
    var def by remember { mutableStateOf(Store.defaultReply(c)) }
    var delay by remember { mutableStateOf(Store.delaySec(c).toString()) }
    var cool by remember { mutableStateOf(Store.cooldownMin(c).toString()) }
    var groups by remember { mutableStateOf(Store.ignoreGroups(c)) }
    var log by remember { mutableStateOf(Store.log(c)) }
    var editing by remember { mutableStateOf<Rule?>(null) }
    val access = remember(tick) { hasAccess(c) }
    LaunchedEffect(tick) { log = Store.log(c) }

    fun saveRules(l: List<Rule>) { rules = l; Store.saveRules(c, l) }

    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text("بوت الرد الآلي لإنستجرام", style = MaterialTheme.typography.headlineSmall) }

        if (!access) item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text("لازم تدّي التطبيق صلاحية قراءة الإشعارات عشان يقدر يرد.")
                    Button(onClick = { c.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }) {
                        Text("فتح الإعدادات")
                    }
                }
            }
        }

        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("تشغيل البوت", Modifier.weight(1f))
                Switch(enabled, { enabled = it; Store.setEnabled(c, it) })
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("تجاهل المجموعات", Modifier.weight(1f))
                Switch(groups, { groups = it; Store.setIgnoreGroups(c, it) })
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(delay, { delay = it.filter(Char::isDigit); Store.setDelaySec(c, delay.toIntOrNull() ?: 0) },
                    label = { Text("تأخير الرد (ثواني)") }, modifier = Modifier.weight(1f), singleLine = true)
                OutlinedTextField(cool, { cool = it.filter(Char::isDigit); Store.setCooldownMin(c, cool.toIntOrNull() ?: 0) },
                    label = { Text("مهلة بين الردود (دقايق)") }, modifier = Modifier.weight(1f), singleLine = true)
            }
        }
        item {
            OutlinedTextField(def, { def = it; Store.setDefaultReply(c, it) },
                label = { Text("رد افتراضي (اتركه فاضي لو مش عايز)") }, modifier = Modifier.fillMaxWidth())
        }

        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("القواعد", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                Button(onClick = { editing = Rule(keywords = "", reply = "") }) { Text("+ قاعدة") }
            }
        }
        items(rules, key = { it.id }) { r ->
            Card(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("لو كتب: ${r.keywords}" + if (r.exact) " (مطابق)" else "")
                        Text("أرد: ${r.reply}", style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(r.enabled, { v -> saveRules(rules.map { if (it.id == r.id) it.copy(enabled = v) else it }) })
                    TextButton(onClick = { editing = r }) { Text("تعديل") }
                    TextButton(onClick = { saveRules(rules.filter { it.id != r.id }) }) { Text("حذف") }
                }
            }
        }

        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("آخر الردود", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = { Store.clearLog(c); log = emptyList() }) { Text("مسح") }
            }
        }
        items(log) { Text(it, style = MaterialTheme.typography.bodySmall) }
    }

    editing?.let { r ->
        var k by remember(r.id) { mutableStateOf(r.keywords) }
        var rep by remember(r.id) { mutableStateOf(r.reply) }
        var ex by remember(r.id) { mutableStateOf(r.exact) }
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text("قاعدة رد") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(k, { k = it }, label = { Text("الكلمات (مفصولة بفاصلة، * لأي رسالة)") })
                    OutlinedTextField(rep, { rep = it }, label = { Text("نص الرد") })
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("مطابقة تامة فقط", Modifier.weight(1f))
                        Switch(ex, { ex = it })
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (k.isNotBlank() && rep.isNotBlank()) {
                        val n = r.copy(keywords = k, reply = rep, exact = ex)
                        saveRules(if (rules.any { it.id == r.id }) rules.map { if (it.id == r.id) n else it } else rules + n)
                        editing = null
                    }
                }) { Text("حفظ") }
            },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("إلغاء") } }
        )
    }
}
