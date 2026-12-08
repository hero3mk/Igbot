package com.mybot.igreply

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.util.Calendar

/**
 * Start screen, drawn to the D2 stills: the status card, the three numbers, the checklist,
 * the last-notification line, the leaderboard, then the quieter blocks below the fold.
 */
@Composable
fun HomeScreen(c: Context, tick: Int, go: (Int) -> Unit) {
    val access = remember(tick) { hasAccess(c) }
    val rules = remember(tick) { Store.rules(c) }
    val activeRules = rules.count { it.enabled }
    val recvToday = Store.getI(c, "recv_" + Store.today(), 0)
    val okToday = Store.lastDays(c, "ok_", 7).firstOrNull() ?: 0
    val players = GameExtras.allScores(c).entries.sortedByDescending { it.value }
    val lastNotif = remember(tick) { Store.getS(c, "lastNotif", "").toLongOrNull() ?: 0L }
    val replyable = remember(tick) { Store.getB(c, "replyable", false) }
    val lastGroup = remember(tick) { Store.getB(c, "lastGroup", false) }
    val noAction = remember(tick) { Store.getI(c, "notifNoAction_" + Store.today(), 0) }
    val tipsAr = listOf(
        "جرّب شاشة تجربة الألعاب عشان تلعب من غير إنستجرام.",
        "اكتب !h اسم_اللعبة في الدايركت عشان تشرحها للاعبين.",
        "حط تأخير عشوائي بين الردود عشان الرد يبان طبيعي.",
        "!daily كل يوم بتزود المكافأة مع الأيام المتتالية.",
        "اعمل نسخة احتياطية من قواعدك من شاشة النسخ الاحتياطي."
    )
    val tipsEn = listOf(
        "Try the Play-test screen to play games without Instagram.",
        "Send !h GAME in a DM to explain a game to players.",
        "Use a random delay between replies so they look natural.",
        "!daily grows the bonus with each day in a row.",
        "Back up your rules from the Backup screen."
    )
    val dayIdx = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
    val tip = tr(tipsAr[dayIdx % tipsAr.size], tipsEn[dayIdx % tipsEn.size])
    val done = listOf(access, rules.isNotEmpty(), Ui.masterOn, players.isNotEmpty()).count { it }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(start = Geo.M, end = Geo.M, top = 14.dp, bottom = 96.dp)
    ) {
        Column(Modifier.fillMaxWidth()) {
            FadeIn(0) {
                Hero(
                    running = access && Ui.masterOn,
                    title = if (access && Ui.masterOn) tr("البوت شغال", "Bot is running")
                    else tr("البوت متوقف", "Bot is paused"),
                    sub = when {
                        !access -> tr("محتاج صلاحية الإشعارات.", "Replix needs notification access.")
                        !Ui.masterOn -> tr("الزرار الرئيسي مقفول.", "The master switch is off.")
                        else -> tr("يرد على إشعارات إنستجرام.", "Replying to Instagram notifications.")
                    },
                    on = Ui.masterOn,
                    onToggle = { Ui.masterOn = it; Store.setB(c, "enabled", it) }
                )
            }
        }
        if (!access) {
            Column(Modifier.fillMaxWidth()) {
                Spacer(Modifier.height(12.dp))
                Row {
                    Box(
                        Modifier.height(40.dp).clip(RoundedCornerShape(12.dp))
                            .background(D2.MAG)
                            .clickable {
                                c.startActivity(
                                    Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }
                            .padding(horizontal = 18.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            tr("فتح إعدادات الإشعارات", "Open notification settings"),
                            color = Color(0xFF1A0710), fontSize = 12.5.sp, fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
        Column(Modifier.fillMaxWidth()) {
            Spacer(Modifier.height(26.dp))
            FadeIn(90) {
                D2Stats(
                    listOf(
                        recvToday.toString() to tr("رسائل", "Messages"),
                        okToday.toString() to tr("ردود", "Replies"),
                        "$activeRules/${rules.size}" to tr("قواعد شغالة", "Active rules")
                    )
                )
            }
        }
        Column(Modifier.fillMaxWidth()) {
            Spacer(Modifier.height(28.dp))
            FadeIn(135) {
                D2SectionTitle(
                    tr("ابدأ من هنا", "Quick start"),
                    Loc.f("%1 من %2", "%1 of %2", done, 4)
                )
                D2CheckRow(access, tr("إعطاء صلاحية الإشعارات", "Grant notification access"))
                D2CheckRow(rules.isNotEmpty(), tr("إضافة قاعدة رد واحدة على الأقل", "Add at least one reply rule"))
                if (rules.isEmpty()) {
                    Text(
                        bidiFix(tr(
                            "من غير قواعد، البوت لسه بيرد على الأوامر (!g و!h وخلافه) وسايب الكلام العادي.",
                            "With no rules the bot still answers commands (!g, !h, ...) and stays quiet on normal talk."
                        )),
                        Modifier.padding(start = 30.dp, top = 4.dp, bottom = 6.dp),
                        fontSize = 11.sp, color = D2.MUT
                    )
                }
                D2CheckRow(Ui.masterOn, tr("تشغيل الزرار الرئيسي", "Turn the master switch on"))
                D2CheckRow(players.isNotEmpty(), tr("جرّب لعبة (من تجربة الألعاب)", "Try a game (from Play-test)"), last = true)
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SmallButton(tr("القواعد", "Rules")) { go(0) }
                    SmallButton(tr("الألعاب", "Games")) { go(1) }
                    SmallButton(tr("تجربة", "Play-test")) { go(10) }
                }
            }
        }
        Column(Modifier.fillMaxWidth()) {
            Spacer(Modifier.height(24.dp))
            FadeIn(180) {
                Hair()
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    D2Glyph("bell", D2.MUT, 18.dp, 1.5.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        tr("آخر إشعار من إنستجرام", "Last Instagram notification"),
                        Modifier.weight(1f), fontSize = 11.5.sp, color = D2.MUT, maxLines = 1
                    )
                    D2Chip(
                        if (lastGroup) tr("جروب", "group") else tr("خاص", "direct"),
                        tint = D2.INK, bg = Geo.SURF_IN
                    )
                }
                Spacer(Modifier.height(8.dp))
                if (lastNotif == 0L) {
                    Text(
                        tr("لسه مفيش إشعارات. ابعت رسالة للبوت على إنستجرام الأول.",
                            "No notifications yet. Message the bot on Instagram first."),
                        fontSize = 11.5.sp, color = D2.MUT
                    )
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        QuietStat(if (replyable) "✅" else "❌", tr("زر رد سريع", "Quick reply"))
                        QuietStat(noAction.toString(), tr("من غير زر", "No button"))
                        QuietStat(ago(lastNotif), tr("آخر مرة", "Last seen"))
                    }
                    if (!replyable) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            tr("لو «من غير زر» بيزيد والرد مش بيشتغل، يبقى إنستجرام هو اللي مش باعت زر رد سريع مع الإشعار. مفيش تطبيق يقدر يرد من غيره.",
                                "If \"no button\" keeps growing while replies fail, Instagram is posting the notification without a quick-reply button. No app can answer without it."),
                            fontSize = 11.sp, color = D2.MUT
                        )
                    }
                }
            }
        }
        Column(Modifier.fillMaxWidth()) {
            Spacer(Modifier.height(22.dp))
            FadeIn(225) {
                D2SectionTitle(tr("المتصدرين", "Leaderboard"))
                if (players.isEmpty()) {
                    Text(
                        bidiFix(tr("لسه مفيش نقاط. ابعت !g.", "No points yet. Send !g.")),
                        Modifier.padding(vertical = 6.dp), fontSize = 12.sp, color = D2.MUT
                    )
                } else {
                    players.take(3).forEachIndexed { i, e ->
                        Row(
                            Modifier.fillMaxWidth().height(38.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            D2Rank(i + 1)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                Users.at(c, e.key), Modifier.weight(1f),
                                fontSize = 12.5.sp, color = D2.INK, maxLines = 1, fontFamily = Mono
                            )
                            Text("${e.value}", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = D2.INK2, fontFamily = Mono)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth().clickable { go(11) }, verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        tr("الترتيب الكامل", "Full ranking"), Modifier.weight(1f),
                        fontSize = 11.5.sp, color = D2.MUT
                    )
                    D2Glyph("chev", D2.MUT, 16.dp, 1.6.dp, flip = true)
                }
            }
        }
        Column(Modifier.fillMaxWidth()) {
            Spacer(Modifier.height(22.dp))
            val left = (Store.getS(c, "snoozeUntil", "0").toLongOrNull() ?: 0L) - System.currentTimeMillis()
            D2SectionTitle(tr("إيقاف مؤقت", "Snooze"))
            Text(
                if (left > 0) Loc.f("الردود واقفة. فاضل %1 دقيقة.", "Replies are paused. %1 minutes left.", (left / 60000) + 1)
                else tr("اقفله شوية من غير ما تقفل التطبيق.", "Pause replies for a while without turning the app off."),
                fontSize = 12.sp, color = D2.MUT
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SmallButton(tr("نص ساعة", "30 min")) {
                    Store.setS(c, "snoozeUntil", (System.currentTimeMillis() + 30 * 60000L).toString())
                }
                SmallButton(tr("ساعتين", "2 hours")) {
                    Store.setS(c, "snoozeUntil", (System.currentTimeMillis() + 120 * 60000L).toString())
                }
                SmallButton(tr("تشغيل", "Resume")) { Store.setS(c, "snoozeUntil", "0") }
            }
        }
        Column(Modifier.fillMaxWidth()) {
            Spacer(Modifier.height(22.dp))
            D2SectionTitle(tr("نصيحة", "Tip"))
            Text(bidiFix(tip), fontSize = 12.sp, color = D2.INK2)
        }
        Column(Modifier.fillMaxWidth()) { D2Version(c) }
    }
}

/** The status card: gradient, magenta glow, the switch on the far side of the reading direction. */
@Composable
private fun Hero(running: Boolean, title: String, sub: String, on: Boolean, onToggle: (Boolean) -> Unit) {
    Box(
        Modifier.fillMaxWidth().height(Geo.HERO_H)
            .clip(RoundedCornerShape(Geo.HERO_R))
            .background(Brush.verticalGradient(listOf(Color(0xFF2E1328), Color(0xFF120B16))))
            .border(1.2.dp, D2.MAG.copy(alpha = 0.31f), RoundedCornerShape(Geo.HERO_R))
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val c = Offset(size.width - 46.dp.toPx(), 18.dp.toPx())
            val r = 84.dp.toPx()
            drawCircle(
                Brush.radialGradient(listOf(D2.MAG.copy(alpha = 0.18f), Color.Transparent), center = c, radius = r),
                radius = r, center = c
            )
        }
        Column(Modifier.align(Alignment.TopStart).padding(start = 16.dp, end = 96.dp, top = 14.dp)) {
            Text(tr("الحالة", "Status"), fontSize = 10.sp, letterSpacing = 0.4.sp, color = D2.MUT)
            Spacer(Modifier.height(3.dp))
            Text(title, fontSize = 26.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold, color = D2.INK, maxLines = 1)
            Spacer(Modifier.height(4.dp))
            Text(sub, fontSize = 11.5.sp, color = D2.MUT, maxLines = 2)
        }
        Column(
            Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            D2Toggle(on, onToggle)
            Spacer(Modifier.height(4.dp))
            Text(
                if (on) tr("مفعّل", "On") else tr("متوقف", "Off"),
                fontSize = 9.5.sp, fontWeight = FontWeight.Medium,
                color = if (on) D2.LIME else D2.MUT
            )
        }
    }
}

@Composable
private fun SmallButton(label: String, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(50)).background(Color.Transparent)
            .border(1.dp, Geo.HAIR2, RoundedCornerShape(50))
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 7.dp)
    ) { Text(label, fontSize = 12.sp, color = D2.INK2) }
}

@Composable
private fun QuietStat(value: String, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(value, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = D2.INK)
        Spacer(Modifier.width(5.dp))
        Text(label, fontSize = 10.5.sp, color = D2.MUT)
    }
}

/** "قبل 3 دقايق" / "3 min ago" for the last-notification line. */
private fun ago(ms: Long): String {
    val mins = ((System.currentTimeMillis() - ms) / 60000L).coerceAtLeast(0L)
    return when {
        mins < 1 -> "الآن"
        mins < 60 -> "$mins د"
        mins < 1440 -> "${mins / 60} س"
        else -> "${mins / 1440} يوم"
    }
}

@Composable
private fun FadeIn(delayMs: Int, content: @Composable ColumnScope.() -> Unit) {
    // the appearance setting turns this off, and so does the render test: a block that is
    // still fading in is not in the picture
    if (!Look.anim) {
        Column(Modifier.fillMaxWidth(), content = content)
        return
    }
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(delayMs.toLong()); shown = true }
    AnimatedVisibility(shown, enter = fadeIn(tween(320)) + slideInVertically(tween(320)) { it / 8 }) {
        Column(Modifier.fillMaxWidth(), content = content)
    }
}
