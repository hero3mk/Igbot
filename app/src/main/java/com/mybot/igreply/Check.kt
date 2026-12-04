package com.mybot.igreply

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Why notifications do not arrive: every switch on the phone that can delay or drop them,
 * checked on the spot, with a button to the exact system screen that fixes it.
 */
@Composable
fun CheckScreen(c: Context) {
    var tick by remember { mutableStateOf(0) }
    val access = remember(tick) { hasAccess(c) }
    val pm = remember { c.getSystemService(Context.POWER_SERVICE) as PowerManager }
    val battery = remember(tick) { pm.isIgnoringBatteryOptimizations(c.packageName) }
    val nm = remember { c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager }
    val dnd = remember(tick) { nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL }
    val channels = remember(tick) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                ReplyService.inst?.getNotificationChannels("com.instagram.android", android.os.Process.myUserHandle())
                    ?.map { it.name to it.importance } ?: emptyList()
            else emptyList()
        } catch (e: Throwable) { emptyList<Pair<CharSequence, Int>>() }
    }
    val seenHour = remember(tick) {
        val cut = System.currentTimeMillis() - 3600_000L
        Store.seenEx(c).count { it.optLong("t") > cut }
    }

    @Composable
    fun impName(v: Int) = when (v) {
        0 -> tr("مقفول (مفيش إشعارات خالص)", "blocked (no notifications at all)")
        1 -> tr("صامت (مش بيظهر على الشاشة)", "silent (no popup)")
        2 -> tr("منخفض", "low")
        3 -> tr("عادي", "default")
        else -> tr("عالي", "high")
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            AppCard(borderColor = if (access && battery && !dnd) OkGreen else ErrRed) {
                Title(tr("🔋 فحص الإشعارات", "🔋 Notification checkup"))
                Hint(tr("كل حاجة هنا بتأثر على وصول إشعارات إنستجرام للبوت.",
                    "Every item here affects whether Instagram notifications reach the bot."))
                Text((if (access) "✅ " else "❌ ") + tr("إذن الإشعارات", "Notification access"),
                    color = if (access) OkGreen else ErrRed)
                if (!access) Button({
                    c.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }) { Text(tr("افتح الإعدادات وفعّل Replix", "Open settings and turn Replix on")) }

                Text((if (battery) "✅ " else "❌ ") + tr("مستثنى من توفير البطارية", "Exempt from battery optimisation"),
                    color = if (battery) OkGreen else ErrRed)
                Hint(tr("من غير الاستثناء ده أندرويد بيأخر أو بيوقف التطبيق في الخلفية، والإشعارات بتوصل متأخرة أو متوصلش.",
                    "Without it Android delays or freezes background apps, and notifications arrive late or never."))
                if (!battery) Button({
                    try {
                        c.startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + c.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    } catch (e: Throwable) {
                        c.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                }) { Text(tr("اسمح بالعمل في الخلفية", "Allow background work")) }

                Text((if (!dnd) "✅ " else "❌ ") + tr("وضع عدم الإزعاج", "Do Not Disturb"),
                    color = if (!dnd) OkGreen else ErrRed)
                if (dnd) Hint(tr("عدم الإزعاج بيمنع ظهور الإشعارات، وبالتالي البوت مش بيشوفها.",
                    "Do Not Disturb hides notifications, so the bot never sees them."))
                OutlinedButton({ tick++ }) { Text(tr("تحديث الفحص", "Check again")) }
            }
        }
        item {
            AppCard {
                Title(tr("قنوات إشعارات إنستجرام", "Instagram notification channels"))
                if (channels.isEmpty()) {
                    Hint(tr("مش قادر أقرا القنوات. لازم إذن الإشعارات يكون مفعّل والخدمة متصلة.",
                        "Cannot read the channels. Notification access must be on and the listener connected."))
                } else {
                    channels.forEach { (name, imp) ->
                        Text("• $name — ${impName(imp)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (imp <= 1) ErrRed else Color.Unspecified)
                    }
                    Hint(tr("لو قناة الرسايل «صامت» أو «مقفول»، الإشعارات بتتأخر أو متوصلش. غيّرها من إعدادات إشعارات إنستجرام في الموبايل.",
                        "If the messages channel is silent or blocked, notifications are delayed or dropped. Change it in Instagram's notification settings on the phone."))
                }
                OutlinedButton({
                    val i = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, "com.instagram.android").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    try { c.startActivity(i) } catch (e: Throwable) { }
                }) { Text(tr("إعدادات إشعارات إنستجرام", "Instagram notification settings")) }
            }
        }
        item {
            AppCard {
                Title(tr("جوه إنستجرام نفسه", "Inside Instagram itself"))
                Text(tr("• افتح الجروب → الإعدادات → Mute messages / Mute notifications: لازم تكون مقفولة.",
                    "• Open the group → settings → Mute messages / Mute notifications: these must be off."))
                Text(tr("• Settings → Notifications → Pause all: لازم تكون مقفولة.",
                    "• Settings → Notifications → Pause all: must be off."))
                Text(tr("• Settings → Notifications → Direct messages: لازم تكون مفعّلة.",
                    "• Settings → Notifications → Direct messages: must be on."))
                Text(tr("• لو الجروب فيه «Mentions only»، البوت مش هيشوف غير اللي بيعمل منشن لك.",
                    "• If the group is set to mentions only, the bot only sees messages that mention you."))
                Text(tr("• آخر حاجة: إنستجرام مش بيبعت إشعار للشات اللي مفتوح على الشاشة. اقفل إنستجرام وابعت من حساب تاني.",
                    "• Last: Instagram does not notify for the chat open on screen. Close Instagram and send from another account."))
            }
        }
        item {
            AppCard(borderColor = if (Read.on(c)) OkGreen else Color.Unspecified) {
                Title(tr("👁 قارئ الشاشة (اختياري)", "👁 Screen reader (optional)"))
                val wanted = remember(tick) { Read.wanted(c) }
                val sys = remember(tick) { Read.enabled(c) }
                Hint(tr("ده مش محتاج يتفعّل عشان البوت يشتغل. بيبقى مفيد في حالة واحدة: الجروبات الكبيرة اللي إنستجرام بيبعتلها عدد الرسايل بس من غير نصها.",
                    "The bot works without this. It helps in one case only: busy groups where Instagram sends a message count and no text."))
                SwitchRow(tr("شغّل قارئ الشاشة", "Turn the screen reader on"), wanted) { v ->
                    Store.setB(c, "accRead", v); tick++
                }
                Text((if (sys) "✅ " else "❌ ") + tr("خدمة الوصول مفعّلة في إعدادات الموبايل", "Accessibility service enabled in the phone settings"),
                    color = if (sys) OkGreen else ErrRed)
                Hint(tr("لازم الاتنين يكونوا مفعّلين: السويتش ده، والخدمة من إعدادات الوصول.",
                    "Both have to be on: this switch, and the service in the accessibility settings."))
                Hint(tr("بيقرا إيه: نص الرسايل في شات إنستجرام المفتوح على الشاشة بس، ومش بيلمس أي حاجة تانية في الموبايل.",
                    "What it reads: the message text of the Instagram chat open on the screen, and nothing else on the phone."))
                Hint(tr("إمتى بيشتغل: والشات مفتوح والشاشة شغالة والموبايل مش مقفول. لو قفلت الشاشة أو خرجت من الشات، مش هيشوف حاجة.",
                    "When it works: only while that chat is open, the screen is on and the phone is unlocked. Lock the phone or leave the chat and it sees nothing."))
                Hint(tr("بيحفظ إيه: نص الرسالة اللي بيرد عليها والرد، في سجل البوت زي أي رسالة تانية. مش بيحفظ باقي الشاشة.",
                    "What it keeps: the message it answers and the reply, in the bot's log like any other message. Nothing else from the screen."))
                Hint(tr("بيتكسر إمتى: لو إنستجرام غيّر شكل الشاشة، القارئ ممكن يوقف لحد ما يتظبط في تحديث.",
                    "When it breaks: if Instagram changes its screen layout, the reader can stop until an update fixes it."))
                Hint(tr("تحذير مهم: البوت بيكتب الرد جوه إنستجرام نفسه ويضغط إرسال. الاستخدام الكتير للطريقة دي ممكن يخلي إنستجرام يقيّد الحساب.",
                    "Important: the bot types the reply inside Instagram itself and presses send. Heavy use of this can get the account limited by Instagram."))
                Button({
                    try {
                        c.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    } catch (e: Throwable) { }
                }) { Text(tr("افتح إعدادات الوصول", "Open accessibility settings")) }
            }
        }
        item {
            AppCard {
                Title(tr("العدادات", "Counters"))
                Text(tr("إشعارات إنستجرام آخر ساعة: $seenHour", "Instagram notifications in the last hour: $seenHour"))
                Text(tr("إجمالي: ${Store.getI(c, "seenN", 0)}", "Total: ${Store.getI(c, "seenN", 0)}"))
                Hint(tr("لو الرقم ده صفر وإنت بتجرب، المشكلة في وصول الإشعار مش في البوت.",
                    "If this is zero while you test, the problem is delivery, not the bot."))
            }
        }
    }
}
