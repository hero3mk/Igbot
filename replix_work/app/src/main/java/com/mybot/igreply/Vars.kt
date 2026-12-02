package com.mybot.igreply

import android.content.Context
import android.os.BatteryManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.random.Random

data class VarItem(val ar: String, val en: String, val token: String)

object Vars {

    val list = listOf(
        VarItem("الاسم", "Name", "%name%"),
        VarItem("الاسم (الأول)", "Name (first)", "%name_first%"),
        VarItem("الاسم (الأخير)", "Name (last)", "%name_last%"),
        VarItem("الاسم (URL)", "Name (URL encoded)", "%name_url_encoded%"),
        VarItem("اسم المحادثة", "Chat name", "%chat_name%"),
        VarItem("اسم المحادثة (URL)", "Chat name (URL encoded)", "%chat_name_url_encoded%"),
        VarItem("الرسالة المستلمة", "Received message", "%message%"),
        VarItem("الرسالة المستلمة (URL)", "Received message (URL encoded)", "%message_url_encoded%"),
        VarItem("الرسالة المستلمة (حد أقصى للطول)", "Received message (max length)", "%message_max_30%"),
        VarItem("عدد الرسائل المستلمة", "Received count", "%received_count%"),
        VarItem("عدد الردود", "Reply count", "%reply_count%"),
        VarItem("عدد الردود (الأفراد)", "Reply count (contacts)", "%reply_count_contacts%"),
        VarItem("عدد الردود (المجموعات)", "Reply count (groups)", "%reply_count_groups%"),
        VarItem("عدد الردود (اليوم)", "Reply count (day)", "%reply_count_day%"),
        VarItem("عدد الردود (الإجمالي)", "Reply count (overall)", "%reply_count_overall%"),
        VarItem("الساعة (24)", "Hour (24h)", "%hour%"),
        VarItem("الساعة (24 مختصر)", "Hour (24h short)", "%hour_short%"),
        VarItem("الساعة (12)", "Hour (12h)", "%hour12%"),
        VarItem("الساعة (12 مختصر)", "Hour (12h short)", "%hour12_short%"),
        VarItem("ص/م", "AM/PM", "%ampm%"),
        VarItem("الدقيقة", "Minute", "%minute%"),
        VarItem("الثانية", "Second", "%second%"),
        VarItem("الملي ثانية", "Millisecond", "%millisecond%"),
        VarItem("اليوم من الشهر", "Day of month", "%day_of_month%"),
        VarItem("اليوم من الشهر (مختصر)", "Day of month (short)", "%day_of_month_short%"),
        VarItem("اليوم من الأسبوع", "Day of week", "%day_of_week%"),
        VarItem("اليوم من الأسبوع (مختصر)", "Day of week (short)", "%day_of_week_short%"),
        VarItem("اليوم من السنة", "Day of year", "%day_of_year%"),
        VarItem("الشهر", "Month", "%month%"),
        VarItem("الشهر (مختصر)", "Month (short)", "%month_short%"),
        VarItem("الشهر (الاسم)", "Month (name)", "%month_name%"),
        VarItem("الشهر (الاسم مختصر)", "Month (name short)", "%month_name_short%"),
        VarItem("السنة", "Year", "%year%"),
        VarItem("العد التنازلي (طابع زمني بالثواني)", "Countdown (unix timestamp seconds)", "%countdown_1893456000%"),
        VarItem("العد التنازلي بالأيام (طابع زمني)", "Countdown (days) (unix timestamp seconds)", "%countdown_days_1893456000%"),
        VarItem("مستوى البطارية", "Battery level", "%battery%"),
        VarItem("اسم التطبيق", "App name", "%app_name%"),
        VarItem("إصدار التطبيق", "App version", "%app_version%"),
        VarItem("مجموعة التقاط (رقم) للتعبير النمطي", "Capturing group (ID) for expert pattern matching", "%group_1%"),
        VarItem("مجموعة التقاط (URL)", "Capturing group (ID) (URL encoded)", "%group_1_url_encoded%"),
        VarItem("عشوائي a–z (الطول)", "Random a–z (length)", "%random_az_8%"),
        VarItem("عشوائي A–Z (الطول)", "Random A–Z (length)", "%random_AZ_8%"),
        VarItem("عشوائي a–z و 0–9 (الطول)", "Random a–z, 0–9 (length)", "%random_az09_8%"),
        VarItem("عشوائي A–Z و 0–9 (الطول)", "Random A–Z, 0–9 (length)", "%random_AZ09_8%"),
        VarItem("عشوائي a–z و A–Z (الطول)", "Random a–z, A–Z (length)", "%random_azAZ_8%"),
        VarItem("عشوائي a–z و A–Z و 0–9 (الطول)", "Random a–z, A–Z, 0–9 (length)", "%random_azAZ09_8%"),
        VarItem("عشوائي ASCII (الطول)", "Random ASCII (length)", "%random_ascii_8%"),
        VarItem("عشوائي رموز ASCII (الطول)", "Random ASCII symbol (length)", "%random_symbol_8%"),
        VarItem("عشوائي مخصص (الطول_أ,ب,ج)", "Random custom (length_A,B,C,...)", "%random_custom_1_A,B,C%"),
        VarItem("رقم عشوائي بين (من_إلى)", "Random number between (from_to)", "%random_number_1_100%")
    )

    private fun battery(c: Context): Int {
        val bm = c.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        return bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
    }

    private fun charset(key: String): String {
        if (key == "ascii") return (33..126).map { it.toChar() }.joinToString("")
        if (key == "symbol") return "!@#$%^&*()-_=+[]{};:,.<>?/"
        val sb = StringBuilder()
        if (key.contains("az")) sb.append("abcdefghijklmnopqrstuvwxyz")
        if (key.contains("AZ")) sb.append("ABCDEFGHIJKLMNOPQRSTUVWXYZ")
        if (key.contains("09")) sb.append("0123456789")
        return sb.toString()
    }

    private fun pick(chars: String, n: Int): String {
        if (chars.isEmpty()) return ""
        val sb = StringBuilder()
        repeat(n.coerceIn(0, 200)) { sb.append(chars[Random.nextInt(chars.length)]) }
        return sb.toString()
    }

    fun apply(c: Context, s: String, name: String, msg: String, groups: List<String>): String {
        var t = s
        val now = Calendar.getInstance()
        val loc = Locale.getDefault()
        fun f(p: String): String = SimpleDateFormat(p, loc).format(now.time)
        fun enc(x: String): String = URLEncoder.encode(x, "UTF-8")
        val parts = name.trim().split(Regex("\\s+"))
        val first = parts.firstOrNull().orEmpty()
        val last = if (parts.size > 1) parts.last() else ""

        // parameterised variables first
        t = Regex("%message_max_(\\d+)%").replace(t) { m -> msg.take(m.groupValues[1].toIntOrNull() ?: 0) }
        t = Regex("%group_(\\d+)_url_encoded%").replace(t) { m ->
            enc(groups.getOrElse(m.groupValues[1].toIntOrNull() ?: 0) { "" })
        }
        t = Regex("%group_(\\d+)%").replace(t) { m ->
            groups.getOrElse(m.groupValues[1].toIntOrNull() ?: 0) { "" }
        }
        t = Regex("%countdown_days_(\\d+)%").replace(t) { m ->
            val left = (m.groupValues[1].toLongOrNull() ?: 0L) * 1000L - System.currentTimeMillis()
            (maxOf(0L, left) / 86_400_000L).toString()
        }
        t = Regex("%countdown_(\\d+)%").replace(t) { m ->
            var sec = maxOf(0L, (m.groupValues[1].toLongOrNull() ?: 0L) - System.currentTimeMillis() / 1000L)
            val d = sec / 86400; sec %= 86400
            val h = sec / 3600; sec %= 3600
            "${d}d ${h}h ${sec / 60}m ${sec % 60}s"
        }
        t = Regex("%random_number_(\\d+)_(\\d+)%").replace(t) { m ->
            val a = m.groupValues[1].toIntOrNull() ?: 0
            val b = m.groupValues[2].toIntOrNull() ?: 0
            if (b > a) Random.nextInt(a, b + 1).toString() else a.toString()
        }
        t = Regex("%random_custom_(\\d+)_([^%]*)%").replace(t) { m ->
            val items = m.groupValues[2].split(",").map { it.trim() }.filter { it.isNotEmpty() }
            val n = (m.groupValues[1].toIntOrNull() ?: 1).coerceIn(0, 200)
            if (items.isEmpty()) "" else (1..n).joinToString("") { items[Random.nextInt(items.size)] }
        }
        t = Regex("%random_([A-Za-z0-9]+)_(\\d+)%").replace(t) { m ->
            pick(charset(m.groupValues[1]), m.groupValues[2].toIntOrNull() ?: 0)
        }

        if (t.contains('%')) {
            val map = linkedMapOf(
                "%name_url_encoded%" to enc(name), "%chat_name_url_encoded%" to enc(name),
                "%name_first%" to first, "%name_last%" to last, "%name%" to name, "%chat_name%" to name,
                "%message_url_encoded%" to enc(msg), "%message%" to msg,
                "%received_count%" to Store.getI(c, "rc_$name", 0).toString(),
                "%reply_count%" to Store.getI(c, "pc_$name", 0).toString(),
                "%reply_count_contacts%" to Store.getI(c, "okInd", 0).toString(),
                "%reply_count_groups%" to Store.getI(c, "okGrp", 0).toString(),
                "%reply_count_day%" to Store.lastDays(c, "ok_", 1)[0].toString(),
                "%reply_count_overall%" to Store.getI(c, "ok", 0).toString(),
                "%hour%" to f("HH"), "%hour_short%" to f("H"), "%hour12%" to f("hh"), "%hour12_short%" to f("h"),
                "%ampm%" to f("a"), "%minute%" to f("mm"), "%second%" to f("ss"), "%millisecond%" to f("SSS"),
                "%day_of_month%" to f("dd"), "%day_of_month_short%" to f("d"),
                "%day_of_week%" to f("EEEE"), "%day_of_week_short%" to f("EEE"), "%day_of_year%" to f("D"),
                "%month%" to f("MM"), "%month_short%" to f("M"), "%month_name%" to f("MMMM"),
                "%month_name_short%" to f("MMM"), "%year%" to f("yyyy"),
                "%battery%" to battery(c).toString(), "%app_name%" to "Replix",
                "%app_version%" to "1.0", "%app_url%" to ""
            )
            map.forEach { (k, v) -> t = t.replace(k, v) }
        }
        return t
    }
}

// ======================= variable picker dialog =======================
@Composable
fun VariablePicker(onPick: (String) -> Unit, onDismiss: () -> Unit) {
    var q by remember { mutableStateOf("") }
    val ar = LocalLang.current == "ar"
    val shown = Vars.list.filter {
        q.isBlank() || it.en.contains(q, true) || it.ar.contains(q, true) || it.token.contains(q, true)
    }
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.padding(14.dp)) {
                Text(tr("المتغيرات", "Variables"), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                OutlinedTextField(
                    q, { q = it }, Modifier.fillMaxWidth().padding(vertical = 8.dp), singleLine = true,
                    label = { Text(tr("بحث", "Search")) }
                )
                LazyColumn(Modifier.heightIn(max = 400.dp)) {
                    items(shown) { v ->
                        Column(Modifier.fillMaxWidth().clickable { onPick(v.token) }.padding(vertical = 8.dp)) {
                            Text(if (ar) v.ar else v.en)
                            Text(v.token, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outline))
                    }
                }
                TextButton(onDismiss, Modifier.align(Alignment.End)) { Text(tr("إلغاء", "Cancel")) }
            }
        }
    }
}
