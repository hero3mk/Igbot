package com.mybot.igreply

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

val LocalLang = compositionLocalOf { "ar" }

/**
 * A command is Latin text inside Arabic sentences, and "!" is a neutral character,
 * so in a right-to-left paragraph it jumps to the end of the word ("hilo!").
 * Wrapping it in a left-to-right isolate keeps the "!" in front everywhere.
 */
fun cmd(s: String): String = "\u2066" + s + "\u2069"

private val cmdToken = Regex(
    "!(?:[A-Za-z][A-Za-z0-9_]*|[0-9]+[a-z]+)" +
        "(?: (?:solo|group|quick|tools|points|stop|quit|help|en|ar|reset|on|off|new|start|end|top|all))?"
)

/** Wrap every command token in a reply so Arabic text cannot flip it. */
fun bidiFix(text: String): String = cmdToken.replace(text) { m -> cmd(m.value) }

/** A titled block with one short fact per line. No box drawing: it breaks in Arabic. */
fun block(title: String, vararg rows: String): String =
    title + "\n\n" + rows.joinToString("\n") { "• $it" }

/** One command per line with its explanation: the short form first, the full command after it. */
fun cmdLines(rows: List<Pair<String, String>>): String =
    rows.joinToString("\n") { (c, label) -> Short.line(c, label) }

/** A titled page of commands: title, blank line, then one command per line. */
fun cmdPage(title: String, rows: List<Pair<String, String>>): String =
    title + "\n\n" + cmdLines(rows)

/**
 * One line of UI text in the current language. English and Arabic are written at the call
 * site; every other language comes from Loc, with English as the fallback.
 */
@Composable
fun tr(ar: String, en: String): String = when (val l = LocalLang.current) {
    "ar" -> ar
    "en" -> en
    else -> Loc.t(en)
}

val OkGreen = Color(0xFF3DDC84)
val ErrRed = Color(0xFFFF5A5A)

// state shared between the top bar and the settings screens
object Ui {
    var masterOn by mutableStateOf(true)
    var winter by mutableStateOf(true)
    /** Set only by the render harness, which has no keyboard: draws the shell as if the IME were open. */
    var imePreview by mutableStateOf(false)
}

@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    borderColor: Color = MaterialTheme.colorScheme.outline,
    content: @Composable ColumnScope.() -> Unit
) {
    val look = LocalCardLook.current
    val d2 = isD2()
    // the D2 look owns its own card: 18dp corners, the surface colour and a hairline,
    // never a coloured outline (the stills have none, and a red edge reads as an alarm)
    Card(
        modifier.fillMaxWidth().animateContentSize(),
        shape = RoundedCornerShape(if (d2) 18.dp else look.radius.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (d2) D2.SURF
            else if (look.filled) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (look.elevated && !d2) 6.dp else 0.dp),
        border = if (d2) BorderStroke(1.dp, Geo.HAIR) else if (look.border) BorderStroke(1.dp, borderColor) else null
    ) {
        Column(
            Modifier.padding(if (d2) 16.dp else 14.dp),
            verticalArrangement = Arrangement.spacedBy(if (d2) 8.dp else 6.dp),
            content = content
        )
    }
}

@Composable
fun Pill(label: String, on: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    val d2 = isD2()
    val bg by animateColorAsState(
        if (on) (if (d2) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f) else MaterialTheme.colorScheme.primary)
        else MaterialTheme.colorScheme.surface, label = "pillBg")
    val fg by animateColorAsState(
        if (on) (if (d2) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onPrimary)
        else MaterialTheme.colorScheme.onSurface, label = "pillFg")
    val edge by animateColorAsState(
        if (on && d2) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outline,
        label = "pillEdge")
    Box(
        Modifier.clip(shape).background(bg).border(1.dp, edge, shape)
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 6.dp)
    ) { Text(label, color = fg, fontSize = 12.sp) }
}

@Composable
fun Title(text: String) = Text(text, fontWeight = FontWeight.Bold, fontSize = 15.sp)

@Composable
fun Hint(text: String) =
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
fun SwitchRow(label: String, v: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(v, onChange)
    }
}

@Composable
fun RadioRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick), verticalAlignment = Alignment.CenterVertically) {
        RadioButton(selected, onClick)
        Text(label)
    }
}

@Composable
fun NumField(label: String, value: Int, modifier: Modifier = Modifier, onChange: (Int) -> Unit) {
    var s by remember { mutableStateOf(value.toString()) }
    OutlinedTextField(
        s,
        { s = it.filter(Char::isDigit).take(6); onChange(s.toIntOrNull() ?: 0) },
        modifier = modifier,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
    )
}

fun fmtTime(m: Int): String = "%02d:%02d".format(m / 60, m % 60)

fun parseTime(s: String): Int? {
    val p = s.trim().split(":")
    if (p.size != 2) return null
    val h = p[0].toIntOrNull() ?: return null
    val m = p[1].toIntOrNull() ?: return null
    if (h !in 0..23 || m !in 0..59) return null
    return h * 60 + m
}

fun fmtClock(t: Long): String =
    if (t <= 0L) "-" else SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(t))

fun fmtDate(t: Long): String =
    if (t <= 0L) "-" else SimpleDateFormat("MM/dd HH:mm:ss", Locale.getDefault()).format(Date(t))

@Composable
fun matchName(i: Int): String = when (i) {
    0 -> tr("كل الرسائل (All)", "All messages")
    1 -> tr("كلمات مفتاحية (Keywords)", "Contains keywords")
    2 -> tr("تطابق تام (Exact)", "Exact match")
    3 -> tr("تشابه (Similarity)", "Similarity match")
    4 -> tr("نمط بعلامات * و ? (Pattern)", "Pattern match (* and ?)")
    5 -> tr("تعبير نمطي (Regex)", "Regex (expert)")
    else -> tr("رسالة ترحيب (Welcome)", "Welcome message")
}

@Composable
fun matchHelp(i: Int): String = when (i) {
    0 -> tr("القاعدة تشتغل على أي رسالة.", "The rule fires on any message.")
    1 -> tr("تشتغل لو الرسالة فيها أي كلمة من الكلمات. مثال: العاب, games", "Fires if the message contains any keyword. Example: games, play")
    2 -> tr("تشتغل لو الرسالة تساوي الكلمة بالظبط.", "Fires only if the whole message equals the keyword.")
    3 -> tr("تشتغل لو الرسالة شبه الكلمة (بتتحمل أخطاء إملائية بسيطة).", "Fires if the message is close to the keyword (tolerates small typos).")
    4 -> tr("* تعني أي نص و ? تعني حرف واحد. مثال: hello*", "* means any text, ? means one character. Example: hello*")
    5 -> tr("تعبير نمطي. اكتب كل نمط في سطر.", "Regular expression. Put each pattern on its own line.")
    else -> tr("تشتغل مع أول رسالة من شخص جديد التطبيق ما شافوش قبل كده.", "Fires on the first message from a contact this app has not seen before.")
}

@Composable
fun reasonText(code: String): String = when (code) {
    "off" -> tr("القاعدة متوقفة", "Rule is off")
    "recipients" -> tr("نوع المحادثة (أفراد/مجموعات) مش مطابق", "Chat type (individual/group) does not match")
    "ignored" -> tr("المرسل في قائمة المستثنين", "Sender is in the ignored list")
    "contact" -> tr("المرسل مش من الأشخاص المحددين", "Sender is not in the specific contacts")
    "text" -> tr("نص الرسالة مش مطابق", "Message text does not match")
    "time" -> tr("خارج الوقت أو اليوم المحدد", "Outside the allowed time/day")
    "screen" -> tr("الشاشة مش مقفولة", "Screen is on")
    "charging" -> tr("الجهاز مش على الشاحن", "Device is not charging")
    "silent" -> tr("الهاتف مش صامت", "Phone is not silent")
    "dnd" -> tr("وضع عدم الإزعاج مش شغال", "Do Not Disturb is off")
    "car" -> tr("وضع السيارة مش شغال", "Car mode is off")
    "after" -> tr("ما اشتغلتش قاعدة قبلها في المدة المحددة", "No earlier rule fired in the set time")
    "prob" -> tr("خسر في الاحتمالية", "Lost the probability roll")
    "AI_NO_KEY" -> tr("مفتاح الذكاء الاصطناعي مش مكتوب", "AI API key is missing")
    "AI_LIMIT" -> tr("وصلت للحد اليومي للردود الذكية", "Daily AI reply limit reached")
    "AI_EMPTY" -> tr("الذكاء الاصطناعي رجّع رد فاضي", "The AI returned an empty reply")
    "NO_REPLY_ACTION" -> tr("إشعار إنستجرام ما فيهوش خاصية الرد", "The Instagram notification has no reply action")
    else -> code
}
