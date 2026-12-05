package com.mybot.igreply

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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

/** Bytes in the shortest form that is still honest: 840 B, 12 KB, 1.4 MB. */
private fun size(b: Long): String = when {
    b <= 0L -> "0"
    b < 1024L -> "$b B"
    b < 1024L * 1024L -> String.format(Locale.US, "%.0f KB", b / 1024.0)
    else -> String.format(Locale.US, "%.1f MB", b / (1024.0 * 1024.0))
}

/**
 * The direct bridge: a script in Termux reads the bot account's conversations with the unofficial
 * API and asks this app for the reply. Works with Instagram closed, which the notification
 * listener and the screen reader cannot do.
 */
@Composable
fun BridgeScreen(c: Context) {
    var tick by remember { mutableStateOf(0) }
    val on = remember(tick) { Store.getB(c, "bridgeOn", false) }
    val running = remember(tick) { BridgeService.running() }
    val svcAt = remember(tick) { Store.getS(c, "bridgeServiceAt", "0").toLongOrNull() ?: 0L }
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
                val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
                SwitchRow(tr("شغّل الربط المباشر", "Turn the direct bridge on"), on) { v ->
                    Store.setB(c, "bridgeOn", v)
                    if (v) {
                        BridgeService.start(c)
                        if (Build.VERSION.SDK_INT >= 33 &&
                            c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                            try { permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) } catch (t: Throwable) { }
                        }
                    } else {
                        BridgeService.stop(c)
                    }
                    tick++
                }
                Text((if (running) "✅ " else "❌ ") + tr("الخدمة شغالة والسيرفر بيسمع", "Service running, server listening"),
                    color = if (running) OkGreen else ErrRed)
                if (svcAt > 0) Hint(tr("الخدمة بدأت: ${fmt.format(Date(svcAt))}", "Service started: ${fmt.format(Date(svcAt))}"))
                Hint(tr("بيشتغل والتطبيق مقفول والشاشة مطفية، وإشعار صغير «Replix bridge is on» بيفضل ظاهر. لو أندرويد قتله، بيرجع لوحده.",
                    "It works with the app closed and the screen off, and a small notification stays up. If Android kills it, it comes back by itself."))
                Hint(tr("البورت 8765، ومحدش يقدر يوصله غير من الموبايل نفسه، ومحتاج التوكن اللي في الأوامر تحت.",
                    "Port 8765, reachable only from this phone, and it needs the token inside the commands below."))
                if (err.isNotEmpty()) Hint(tr("آخر خطأ: $err", "Last error: $err"))
                Text(tr("اتكلم آخر مرة: ${ago(lastAt)}", "Last message: ${ago(lastAt)}"), style = MaterialTheme.typography.bodySmall)
                Text(tr("رسايل اترد عليها: $handled", "Messages answered: $handled"), style = MaterialTheme.typography.bodySmall)
                val (_, srx, stx) = remember(tick) { Store.stats(c) }
                val statAt = remember(tick) { Store.getS(c, "statAt", "0").toLongOrNull() ?: 0L }
                Text(tr("بيانات النهارده: نزل ${size(srx)} · طلع ${size(stx)}",
                    "Data today: ${size(srx)} down · ${size(stx)} up"), style = MaterialTheme.typography.bodySmall)
                Hint(tr("ده اللي الربط استهلكه من نت الموبايل النهارده. لو السكريبت لسه ما اتشغلش بعد آخر تحديث، الرقم بيفضل صفر.",
                    "This is what the bridge used of the phone's data today. If the script has not run since the last update, the number stays at zero."))
                if (statAt > 0) Hint(tr("العدّاد اتحدّث: ${ago(statAt)}", "Counter updated: ${ago(statAt)}"))
                Text(tr("اتشغل: ${if (started > 0) fmt.format(Date(started)) else "—"}", "Started: ${if (started > 0) fmt.format(Date(started)) else "—"}"),
                    style = MaterialTheme.typography.bodySmall)
                OutlinedButton({ tick++ }) { Text(tr("تحديث", "Refresh")) }
            }
        }
        item {
            AppCard {
                Title(tr("إزاي بيسمع؟", "How it listens"))
                val rt = remember(tick) { Store.getB(c, "bridgeRealtime", true) }
                SwitchRow(tr("استخدم الاتصال المباشر (أسرع)", "Use the live connection (faster)"), rt) { v ->
                    Store.setB(c, "bridgeRealtime", v); tick++
                }
                Hint(tr("مفعّل: الرسالة بتوصل في ثانية تقريبًا من غير أي سؤال متكرر، وفيه فحص احتياطي خفيف كل الفترة اللي تحت عشان لو حاجة فاتت.",
                    "On: a message arrives in about a second with no repeated asking, plus one light safety check at the interval below in case something was missed."))
                Hint(tr("مقفول أو فشل مرتين: يرجع يسأل بنفسه كل الفترة اللي تحت.",
                    "Off, or after two failures: it goes back to asking on its own at the interval below."))
            }
        }
        item {
            AppCard {
                Title(tr("الفاصل الاحتياطي", "Fallback interval"))
                val cur = remember(tick) { Bridge.poll(c) }
                Text(tr("كل $cur ثانية", "Every $cur seconds"), style = MaterialTheme.typography.bodyMedium)
                listOf(5, 10, 15, 30, 60).forEach { v ->
                    RadioRow(tr("$v ثانية", "$v seconds"), cur == v) {
                        Store.setI(c, "bridgePoll", v); tick++
                    }
                }
                Hint(tr("بعد ما تغيّر أي إعداد هنا: ارجع لـ Termux، اضغط Ctrl+C، واكتب python ~/bridge.py تاني. مش محتاج تنزّل السكريبت من جديد.",
                    "After changing anything here: go back to Termux, press Ctrl+C, and run python ~/bridge.py again. No need to download the script again."))
                Hint(tr("ده مش شغال غير لما الاتصال المباشر يكون مقفول أو فشل. 30 ثانية = 120 طلب في الساعة لكل محادثة، 10 = 360، 5 = 720.",
                    "This only runs when the live connection is off or failed. 30s = 120 requests an hour per conversation, 10s = 360, 5s = 720."))
                Spacer(Modifier.height(10.dp))
                Title(tr("فحص الاحتياط", "Safety check"))
                val sm = remember(tick) { Bridge.safetyMinutes(c) }
                Text(tr("كل $sm دقيقة", "Every $sm minutes"), style = MaterialTheme.typography.bodyMedium)
                listOf(2, 5, 10, 30).forEach { v ->
                    RadioRow(tr("$v دقيقة", "$v minutes"), sm == v) {
                        Store.setI(c, "bridgeSafety", v); tick++
                    }
                }
                Hint(tr("ده فحص خفيف بيشتغل والاتصال المباشر شغال، عشان يلقط أي رسالة فاتت. 10 دقايق هي الافتراضي: الاتصال المباشر هو الطريق الأساسي.",
                    "A light check that runs while the live connection is on, to catch anything it missed. 10 minutes is the default: the live connection is the main path."))
                Hint(tr("الاستهلاك: كل فحص بياخد حوالي 5 كيلو لكل محادثة متابعة، يعني 10 دقايق ≈ 0.7 ميجا في اليوم للمحادثة الواحدة، و2 دقيقة ≈ 3.6 ميجا. الاتصال المباشر نفسه أقل من 0.3 ميجا في اليوم.",
                    "Cost: each check is about 5 KB per watched conversation, so 10 minutes is about 0.7 MB a day per conversation and 2 minutes about 3.6 MB. The live connection itself is under 0.3 MB a day."))
            }
        }
        item {
            AppCard {
                Title(tr("الخطوات على الموبايل", "Steps on the phone"))
                Text(tr("1. سيب السويتش فوق شغال.", "1. Leave the switch above on."))
                Text(tr("2. اضغط «انسخ الأوامر» تحت.", "2. Tap \"Copy the commands\" below."))
                Text(tr("3. افتح Termux والصقهم مرة واحدة. أول سطر بينزّل السكريبت من التطبيق، والتاني بيشغّله.",
                    "3. Open Termux and paste them once. The first line downloads the script from the app, the last one runs it."))
                Text(tr("4. أول مرة هيسألك يوزر وباسورد حساب البوت (الباسورد مش بيظهر وانت بتكتبه)، وبعدها بيعرض المحادثات ويطلب أرقام اللي تتابعه.",
                    "4. The first time it asks for the bot account's username and password (the password is not shown as you type), then lists the conversations and asks for the numbers to watch."))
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
                Hint(tr("لو السكريبت قال إن نسخة المكتبة قديمة، نفّذ السطر اللي بين علامة # وبعدين شغّله تاني.",
                    "If the script says the library version is old, run the line starting with # and start it again."))
                Hint(tr("لو عايز توقف: ارجع لـ Termux واضغط Ctrl+C. ولو عايز تشغله من غير ما تكتب الباسورد كل مرة، حط الباسورد في ملف ~/.replix_pass.",
                    "To stop: go back to Termux and press Ctrl+C. To start it without typing the password, put it in ~/.replix_pass."))
            }
        }
        item {
            AppCard {
                Title(tr("المخاطر", "The risk"))
                Hint(tr("الطريقة دي بتستخدم إنستجرام من غير التطبيق الرسمي، وده ضد شروط إنستجرام. حساب البوت ممكن يتقيد أو يتبند، ولو حصل ده قولي وأنا أرجّعك للطريقة القديمة (الإشعارات وقارئ الشاشة).",
                    "This uses Instagram without the official app, which is against Instagram's terms. The bot account can be restricted or banned. If that happens, tell me and I switch you back to the old way (notifications and the screen reader)."))
                Hint(tr("عشان تقلل الخطر: سيب الاتصال المباشر شغال بدل السؤال المتكرر، ومتبعتش رسايل كتير، ولو الإرسال اتوقف سيبه 15 دقيقة من غير ما تعيد المحاولة.",
                    "To keep the risk low: leave the live connection on instead of repeated asking, do not send in bursts, and if sending stops leave it 15 minutes instead of retrying."))
                Hint(tr("التطبيق بيسجّل كل رسالة وردها في السجل، زي أي رسالة تانية. الباسورد مش بيتخزن في التطبيق خالص، هو في Termux بس.",
                    "The app logs each message and its reply in the history, like any other message. The password is never stored in the app, only in Termux."))
            }
        }
    }
}
