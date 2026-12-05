package com.mybot.igreply

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * The direct bridge: a script in Termux reads the bot account's conversations with the unofficial
 * API and asks this app for the reply. Works with Instagram closed, which the notification
 * listener and the screen reader cannot do.
 */
@Composable
fun BridgeScreen(c: Context) {
    var tick by remember { mutableStateOf(0) }
    val on = remember(tick) { Store.getB(c, "bridgeOn", false) }
    val running = remember(tick) { Bridge.running() }
    val handled = remember(tick) { Bridge.handled }
    val lastAt = remember(tick) { Bridge.lastAt }
    val err = remember(tick) { Bridge.error() }
    val started = remember(tick) { Store.getS(c, "bridgeStartedAt", "0").toLongOrNull() ?: 0L }
    val fmt = SimpleDateFormat("MM-dd HH:mm", Locale.US)

    @Composable
    fun ago(t: Long): String {
        if (t <= 0L) return tr("لسه", "not yet")
        val m = (System.currentTimeMillis() - t) / 60000
        return when {
            m < 1 -> tr("دلوقتي", "just now")
            m < 60 -> tr("من $m دقيقة", "$m min ago")
            else -> tr("من ${m / 60} ساعة", "${m / 60} h ago")
        }
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            AppCard(borderColor = if (running) OkGreen else Color.Unspecified) {
                Title(tr("🔌 الربط المباشر", "🔌 Direct bridge"))
                Hint(tr("ده اللي بيقرا الجروبات الكبيرة اللي إنستجرام بيبعتلها عدد الرسايل بس من غير نصها. بيشتغل والشات مقفول، لأن البوت بيسأل حساب البوت نفسه.",
                    "This is what reads the busy groups where Instagram sends a count and no text. It works with the chat closed, because the bot asks the bot account itself."))
                SwitchRow(tr("شغّل الربط المباشر", "Turn the direct bridge on"), on) { v ->
                    Store.setB(c, "bridgeOn", v)
                    if (v) Bridge.start(c) else Bridge.stop()
                    tick++
                }
                Text((if (running) "✅ " else "❌ ") + tr("السيرفر شغال على الموبايل", "Server running on the phone"),
                    color = if (running) OkGreen else ErrRed)
                Hint(tr("البورت 8765، ومحدش يقدر يوصله غير من الموبايل نفسه، ومحتاج التوكن اللي تحت.",
                    "Port 8765, reachable only from this phone, and it needs the token below."))
                if (err.isNotEmpty()) Hint(tr("آخر خطأ: $err", "Last error: $err"))
                Text(tr("اتكلم آخر مرة: ${ago(lastAt)}", "Last message: ${ago(lastAt)}"), style = MaterialTheme.typography.bodySmall)
                Text(tr("رسايل اترد عليها: $handled", "Messages answered: $handled"), style = MaterialTheme.typography.bodySmall)
                Text(tr("اتشغل: ${if (started > 0) fmt.format(Date(started)) else "—"}", "Started: ${if (started > 0) fmt.format(Date(started)) else "—"}"),
                    style = MaterialTheme.typography.bodySmall)
                OutlinedButton({ tick++ }) { Text(tr("تحديث", "Refresh")) }
            }
        }
        item {
            AppCard {
                Title(tr("كل قد إيه يسأل؟", "How often it checks"))
                val cur = remember(tick) { Bridge.poll(c) }
                Text(tr("كل $cur ثانية", "Every $cur seconds"), style = MaterialTheme.typography.bodyMedium)
                listOf(5, 10, 15, 30, 60).forEach { v ->
                    RadioRow(tr("$v ثانية", "$v seconds"), cur == v) {
                        Store.setI(c, "bridgePoll", v); tick++
                    }
                }
                Hint(tr("بعد ما تغيّر الرقم: ارجع لـ Termux، اضغط Ctrl+C، واكتب python ~/bridge.py تاني. مش محتاج تنزّل السكريبت من جديد.",
                    "After changing it: go back to Termux, press Ctrl+C, and run python ~/bridge.py again. No need to download the script again."))
                Hint(tr("كل ما الرقم يقل، الرد يبقى أسرع، وعدد الطلبات على حساب البوت يزيد. الفرق محسوب تحت.",
                    "The smaller the number, the faster the reply and the more requests against the bot account."))
                Hint(tr("الحد الأدنى 3 ثواني. 30 ثانية = 120 طلب في الساعة لكل محادثة. 10 ثواني = 360. 5 ثواني = 720.",
                    "Floor is 3 seconds. 30s = 120 requests an hour per conversation. 10s = 360. 5s = 720."))
            }
        }
        item {
            AppCard {
                Title(tr("الخطوات على الموبايل", "Steps on the phone"))
                Text(tr("1. افتح Termux (انت مركبه عندك).", "1. Open Termux (already installed)."))
                Text(tr("2. الصق أول 3 سطور مرة واحدة لتجهيز بايثون والمكتبة.", "2. Paste the first 3 lines once to set up Python and the library."))
                Text(tr("3. بعدها الصق آخر سطرين لتشغيل الربط.", "3. Then paste the last 2 lines to start the bridge."))
                Text(tr("4. أول مرة هيسألك يوزر وباسورد حساب البوت، وبعدها هيسألك تختار المحادثات اللي يتابعها بالأرقام.",
                    "4. The first time it asks for the bot account's username and password, then which conversations to watch by number."))
                Text(tr("5. سيب Termux شغال في الخلفية، وموبايلك على الشاحن.",
                    "5. Leave Termux running in the background, with the phone on the charger."))
                val cmds = remember(tick) { Bridge.commands(c) }
                Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.small) {
                    Text(cmds, fontFamily = FontFamily.Monospace, fontSize = 11.sp,
                        modifier = Modifier.padding(8.dp))
                }
                Button({
                    try {
                        val cm = c.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("Replix bridge", cmds))
                    } catch (t: Throwable) { }
                }) { Text(tr("انسخ الأوامر", "Copy the commands")) }
                Hint(tr("لو عايز توقف: ارجع لـ Termux واضغط Ctrl+C. ولو عايز تشغله من غير ما تكتب الباسورد كل مرة، حط الباسورد في ملف ~/.replix_pass.",
                    "To stop: go back to Termux and press Ctrl+C. To start it without typing the password, put it in ~/.replix_pass."))
            }
        }
        item {
            AppCard {
                Title(tr("المخاطر", "The risk"))
                Hint(tr("الطريقة دي بتستخدم إنستجرام من غير التطبيق الرسمي، وده ضد شروط إنستجرام. حساب البوت ممكن يتقيد أو يتبند، ولو حصل ده قولي وأنا أرجّعك للطريقة القديمة (الإشعارات وقارئ الشاشة).",
                    "This uses Instagram without the official app, which is against Instagram's terms. The bot account can be restricted or banned. If that happens, tell me and I switch you back to the old way (notifications and the screen reader)."))
                Hint(tr("عشان تقلل الخطر: سيب الشات مقفول ومتبعتش رسايل كتير، والموبايل على نفس الشبكة، ولو الإرسال اتوقف سيبه 15 دقيقة من غير ما تعيد المحاولة.",
                    "To keep the risk low: leave the chat closed, do not send in bursts, keep the phone on the same network, and if sending stops leave it 15 minutes instead of retrying."))
                Hint(tr("التطبيق بيسجّل كل رسالة وردها في السجل، زي أي رسالة تانية. الباسورد مش بيتخزن في التطبيق خالص، هو في Termux بس.",
                    "The app logs each message and its reply in the history, like any other message. The password is never stored in the app, only in Termux."))
            }
        }
    }
}
