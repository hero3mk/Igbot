package com.mybot.igreply

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DrawerState
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** The drawer rows, in screen order. */
val NAV_ITEMS = listOf(
    Triple("clipboard", "القواعد", "Rules"),
    Triple("pad", "الألعاب", "Games"),
    Triple("swap", "استبدال الردود", "Answer Replacements"),
    Triple("flask", "اختبار القواعد", "Test Your Rules"),
    Triple("clock", "سجل الردود", "Reply History"),
    Triple("bars", "الإحصائيات", "Statistics"),
    Triple("sliders", "الإعدادات", "Settings"),
    Triple("bolt", "الأتمتة", "Automation"),
    Triple("chip", "الذكاء الاصطناعي", "AI Integrations"),
    Triple("archive", "النسخ الاحتياطي والاستيراد", "Backup & Import"),
    Triple("bubble", "تجربة الألعاب", "Play-test"),
    Triple("crown", "المتصدرين", "Leaderboard"),
    Triple("home", "الرئيسية", "Home"),
    Triple("info", "عن التطبيق", "About"),
    Triple("palette", "المظهر والثيمات", "Appearance & themes"),
    Triple("pen", "محتواي", "My content"),
    Triple("pulse", "التشخيص", "Diagnostics"),
    Triple("bell", "فحص الإشعارات", "Notification checkup"),
    Triple("plug", "الربط المباشر", "Direct bridge")
)

/**
 * The drawer over the live screen. The screen behind is blurred, so it still shows through the
 * panel as light and shape without two sets of words fighting. Blur needs Android 12; on anything
 * older the panel turns nearly solid instead of leaving text legible underneath.
 */
@Composable
fun D2DrawerHost(
    drawerState: DrawerState,
    lang: String,
    version: String,
    items: List<Triple<String, String, String>>,
    screen: Int,
    anim: Boolean,
    onPick: (Int) -> Unit,
    content: @Composable () -> Unit
) {
    val frosted = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val open = drawerState.isOpen || (drawerState.isAnimationRunning && drawerState.targetValue == DrawerValue.Open)
    ModalNavigationDrawer(
        drawerState = drawerState,
        scrimColor = Color.Black.copy(alpha = if (frosted) 0.40f else 0.62f),
        drawerContent = {
            D2DrawerSheet(lang, version, items, screen, anim, if (frosted) 0.80f else 0.97f, onPick)
        }
    ) {
        Box(if (frosted && open) Modifier.blur(22.dp, BlurredEdgeTreatment.Unbounded) else Modifier) {
            content()
        }
    }
}

/**
 * The panel itself: translucent on purpose, a hairline edge instead of a shadow.
 */
@Composable
fun D2DrawerSheet(
    lang: String,
    version: String,
    items: List<Triple<String, String, String>>,
    screen: Int,
    anim: Boolean,
    panelAlpha: Float = 0.86f,
    onPick: (Int) -> Unit
) {
    ModalDrawerSheet(
        Modifier.width(264.dp),
        drawerShape = RoundedCornerShape(0.dp),
        drawerContainerColor = D2.BG.copy(alpha = panelAlpha),
        drawerContentColor = D2.INK,
        drawerTonalElevation = 0.dp
    ) {
        Box(Modifier.fillMaxSize().border(1.dp, Geo.HAIR)) {
            // the panel is full height, so it carries the bars itself: its first row must clear
            // the clock and its last row the gesture bar
            Column(
                Modifier.verticalScroll(rememberScrollState())
                    .statusBarsPadding().navigationBarsPadding()
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(18.dp, 18.dp, 18.dp, 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("REPLIX", fontSize = 20.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp, color = D2.INK)
                    Spacer(Modifier.width(8.dp))
                    Box(Modifier.height(4.dp).width(4.dp).clip(RoundedCornerShape(50)).background(D2.CY))
                }
                Text(
                    "v" + version + "  ·  " + tr("رد تلقائي على إنستجرام", "Instagram auto-reply"),
                    fontSize = 11.sp, color = D2.MUT, modifier = Modifier.padding(18.dp, 0.dp, 18.dp, 10.dp)
                )
                Hair()
                val heads = mapOf(
                    0 to tr("الردود", "Replies"),
                    6 to tr("الإعدادات", "Settings"),
                    10 to tr("الألعاب والترتيب", "Games and ranking"),
                    13 to tr("معلومات", "Info")
                )
                items.forEachIndexed { i, it ->
                    heads[i]?.let { h ->
                        Text(
                            h.uppercase(), fontSize = 10.sp, letterSpacing = 1.sp, color = D2.MUT,
                            modifier = Modifier.padding(20.dp, 14.dp, 20.dp, 4.dp)
                        )
                    }
                    val on = screen == i
                    val rowBg by animateColorAsState(
                        if (on) D2.CY.copy(alpha = 0.14f) else Color.Transparent,
                        animationSpec = tween(if (anim) 200 else 0), label = "rowBg"
                    )
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 1.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(rowBg)
                            .clickable { onPick(i) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        D2Icon(it.first, if (on) D2.CY else D2.INK2, 17.dp, 1.5.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            if (lang == "ar") it.second else it.third,
                            fontSize = 13.sp,
                            fontWeight = if (on) FontWeight.Medium else FontWeight.Normal,
                            color = if (on) D2.CY else D2.INK
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}
