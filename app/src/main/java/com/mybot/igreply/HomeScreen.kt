package com.mybot.igreply

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import kotlinx.coroutines.delay
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Calendar

/** Start screen: status, today's numbers, setup checklist and a tip. [go] switches to another screen by index. */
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

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            FadeIn(0) {
            AppCard(borderColor = if (access && Ui.masterOn) OkGreen else ErrRed) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(if (access && Ui.masterOn) tr("البوت شغال ✅", "Bot is running ✅")
                        else tr("البوت مش شغال ⚠️", "Bot is not running ⚠️"), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Hint(when {
                            !access -> tr("لازم تدّي Replix صلاحية قراءة الإشعارات.", "Replix needs notification access.")
                            !Ui.masterOn -> tr("الزرار الرئيسي مقفول.", "The master switch is off.")
                            else -> tr("بيرد على إشعارات إنستجرام.", "Replying to Instagram notifications.")
                        })
                    }
                    Switch(Ui.masterOn, { Ui.masterOn = it; Store.setB(c, "enabled", it) })
                }
                if (!access) {
                    Button({
                        c.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }) { Text(tr("فتح إعدادات الإشعارات", "Open notification settings")) }
                }
            }
            }
        }
        item {
            FadeIn(90) {
            AppCard {
                Title(tr("النهارده", "Today"))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Stat(recvToday.toString(), tr("رسائل", "Messages"))
                    Stat(okToday.toString(), tr("ردود", "Replies"))
                    Stat("$activeRules/${rules.size}", tr("قواعد شغالة", "Active rules"))
                }
            }
            }
        }
        item {
            FadeIn(135) {
            AppCard(borderColor = if (lastNotif > 0L && !replyable) ErrRed else MaterialTheme.colorScheme.outline) {
                Title(tr("آخر إشعار من إنستجرام", "Last Instagram notification"))
                if (lastNotif == 0L) {
                    Hint(tr("لسه مفيش إشعارات. ابعت رسالة للبوت على إنستجرام الأول.", "No notifications yet. Message the bot on Instagram first."))
                } else {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        Stat(if (lastGroup) tr("جروب", "group") else tr("خاص", "direct"), tr("نوع المحادثة", "Chat type"))
                        Stat(if (replyable) "✅" else "❌", tr("زر رد سريع", "Quick reply"))
                        Stat(noAction.toString(), tr("من غير زر", "No button"))
                    }
                    Hint(tr("آخر إشعار: " + ago(lastNotif), "Last seen: " + ago(lastNotif)))
                    if (!replyable) Hint(tr("لو الرقم «من غير زر» بيزيد والرد مش بيشتغل، يبقى إنستجرام هو اللي مش باعت زر رد سريع مع الإشعار. مفيش تطبيق يقدر يرد من غير الزر ده، وده حد من إنستجرام مش من Replix.", "If \"no button\" keeps growing while replies fail, Instagram is posting that notification without a quick-reply button. No app can answer without it: that is an Instagram limit, not Replix."))
                }
            }
            }
        }
        item {
            FadeIn(180) {
            AppCard {
                Title(tr("ابدأ من هنا", "Quick start"))
                Check(access, tr("إعطاء صلاحية الإشعارات", "Grant notification access"))
                Check(rules.isNotEmpty(), tr("إضافة قاعدة رد واحدة على الأقل", "Add at least one reply rule"))
                if (rules.isEmpty()) Hint(bidiFix(tr(
                    "من غير قواعد، البوت لسه بيرد على الأوامر (!g و!h وخلافه) وسايب الكلام العادي. القواعد للرد التلقائي بس.",
                    "With no rules the bot still answers commands (!g, !h, ...) and stays quiet on normal talk. Rules are only for automatic replies.")))
                Check(Ui.masterOn, tr("تشغيل الزرار الرئيسي", "Turn the master switch on"))
                Check(players.isNotEmpty(), tr("جرّب لعبة (من تجربة الألعاب)", "Try a game (from Play-test)"))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton({ go(0) }) { Text(tr("القواعد", "Rules")) }
                    OutlinedButton({ go(1) }) { Text(tr("الألعاب", "Games")) }
                    OutlinedButton({ go(10) }) { Text(tr("تجربة", "Play-test")) }
                }
            }
            }
        }
        item {
            FadeIn(270) {
            AppCard {
                Title(tr("المتصدرين 🏆", "Leaderboard 🏆"))
                if (players.isEmpty()) Hint(bidiFix(tr("لسه مفيش نقاط. ابعت !g.", "No points yet. Send !g.")))
                players.take(3).forEachIndexed { i, e ->
                    Text(listOf("🥇", "🥈", "🥉")[i] + " " + Users.at(c, e.key) + " — ${e.value}")
                }
                OutlinedButton({ go(11) }) { Text(tr("كل الترتيب", "Full ranking")) }
            }
            }
        }
        item {
            AppCard {
                Title(tr("⏸ إيقاف مؤقت", "⏸ Snooze"))
                val left = (Store.getS(c, "snoozeUntil", "0").toLongOrNull() ?: 0L) - System.currentTimeMillis()
                if (left > 0) Text(tr("البوت واقف دلوقتي. فاضل ${(left / 60000) + 1} دقيقة.", "Replies are paused. ${(left / 60000) + 1} minutes left."))
                else Hint(tr("اقفله شوية من غير ما تقفل التطبيق.", "Pause replies for a while without turning the app off."))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Pill(tr("نص ساعة", "30 min"), false) { Store.setS(c, "snoozeUntil", (System.currentTimeMillis() + 30 * 60000L).toString()) }
                    Pill(tr("ساعتين", "2 hours"), false) { Store.setS(c, "snoozeUntil", (System.currentTimeMillis() + 120 * 60000L).toString()) }
                    Pill(tr("تشغيل", "Resume"), false) { Store.setS(c, "snoozeUntil", "0") }
                }
            }
        }
        item { AppCard { Title(tr("💡 نصيحة", "💡 Tip")); Text(bidiFix(tip)) } }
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
private fun Stat(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Hint(label)
    }
}

@Composable
private fun Check(done: Boolean, label: String) {
    Text((if (done) "✅ " else "⬜ ") + label)
}

@Composable
private fun FadeIn(delayMs: Int, content: @Composable () -> Unit) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(delayMs.toLong()); shown = true }
    AnimatedVisibility(shown, enter = fadeIn(tween(350)) + slideInVertically(tween(350)) { it / 6 }) { content() }
}
