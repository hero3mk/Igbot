package com.mybot.igreply

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var tick by mutableIntStateOf(0)

    override fun onResume() {
        super.onResume(); tick++
        // after a reinstall the listener can stay enabled but not connected until a rebind
        try {
            if (hasAccess(this)) {
                android.service.notification.NotificationListenerService.requestRebind(
                    android.content.ComponentName(this, ReplyService::class.java))
            }
        } catch (_: Throwable) { }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val prevHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { th, e ->
            Crash.note(this, "app", e)
            prevHandler?.uncaughtException(th, e)
        }
        super.onCreate(savedInstanceState)
        // a build signed with another key is not ours: show why instead of running it
        if (Sign.refused(this)) { setContent { ReplixTheme { SignWall() } }; return }
        // one-time: anything still stored as plain text becomes AES-GCM ciphertext
        Sec.migrate(this)
        Ui.masterOn = Store.getB(this, "enabled", true)
        Ui.winter = Store.getB(this, "winter", true)
        if (Store.getB(this, "bridgeOn", false)) BridgeService.start(this)
        Look.load(this)
        // phone language by default, a picked one if he chose it; also sets the bot's default
        Loc.apply(this)
        setContent { ReplixApp(this, tick) }
    }
}

private data class NavItem(val index: Int, val ar: String, val en: String, val emoji: String)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReplixApp(c: Context, tick: Int) {
    val lang = Loc.current
    val conf = LocalConfiguration.current   // re-resolve when the phone language changes
    LaunchedEffect(conf) { Loc.apply(c) }
    var screen by remember { mutableStateOf(12) }
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val d2 = isD2()
    val anim = Look.anim

    val items = listOf(
        Triple("📋", "القواعد", "Rules"),
        Triple("🎮", "الألعاب", "Games"),
        Triple("🔁", "استبدال الردود", "Answer Replacements"),
        Triple("🧪", "اختبار القواعد", "Test Your Rules"),
        Triple("🕘", "سجل الردود", "Reply History"),
        Triple("📊", "الإحصائيات", "Statistics"),
        Triple("⚙️", "الإعدادات", "Settings"),
        Triple("🤖", "الأتمتة", "Automation"),
        Triple("🧠", "الذكاء الاصطناعي", "AI Integrations"),
        Triple("💾", "النسخ الاحتياطي والاستيراد", "Backup & Import"),
        Triple("💬", "تجربة الألعاب", "Play-test"),
        Triple("🏆", "المتصدرين", "Leaderboard"),
        Triple("🏠", "الرئيسية", "Home"),
        Triple("ℹ️", "عن التطبيق", "About"),
        Triple("🎨", "المظهر والثيمات", "Appearance & themes"),
        Triple("✍️", "محتواي", "My content"),
        Triple("🩺", "التشخيص", "Diagnostics"),
        Triple("🔋", "فحص الإشعارات", "Notification checkup"),
        Triple("🔌", "الربط المباشر", "Direct bridge")
    )
    val title = if (lang == "ar") items[screen].second else items[screen].third

    CompositionLocalProvider(
        LocalLang provides lang,
        LocalLayoutDirection provides (if (Loc.isRtl(lang)) LayoutDirection.Rtl else LayoutDirection.Ltr)
    ) {
        ReplixTheme {
            ModalNavigationDrawer(
                drawerState = drawer,
                scrimColor = Color.Black.copy(alpha = 0.55f),
                drawerContent = {
                    ModalDrawerSheet(
                        Modifier.width(264.dp),
                        drawerContainerColor = MaterialTheme.colorScheme.surface
                    ) {
                        Column(Modifier.verticalScroll(rememberScrollState())) {
                            Row(Modifier.fillMaxWidth().padding(18.dp, 18.dp, 18.dp, 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("REPLIX", fontSize = 20.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp,
                                    color = MaterialTheme.colorScheme.onSurface)
                                Spacer(Modifier.width(8.dp))
                                Box(Modifier.height(4.dp).width(4.dp).clip(RoundedCornerShape(50))
                                    .background(MaterialTheme.colorScheme.primary))
                            }
                            Text("v" + appVersion(c) + "  ·  " + tr("رد تلقائي على إنستجرام", "Instagram auto-reply"),
                                fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(18.dp, 0.dp, 18.dp, 10.dp))
                            Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outline))
                            val heads = mapOf(
                                0 to tr("الردود", "Replies"),
                                6 to tr("الإعدادات", "Settings"),
                                10 to tr("الألعاب والترتيب", "Games and ranking"),
                                13 to tr("معلومات", "Info")
                            )
                            items.forEachIndexed { i, it ->
                                heads[i]?.let { h ->
                                    Text(h.uppercase(), fontSize = 10.sp, letterSpacing = 1.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(20.dp, 14.dp, 20.dp, 4.dp))
                                }
                                val on = screen == i
                                val rowBg by animateColorAsState(
                                    if (on) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else Color.Transparent,
                                    animationSpec = tween(if (anim) 200 else 0), label = "rowBg")
                                Row(
                                    Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 1.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(rowBg)
                                        .clickable { screen = i; scope.launch { drawer.close() } }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(it.first, fontSize = 14.sp)
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        if (lang == "ar") it.second else it.third,
                                        fontSize = 13.sp,
                                        fontWeight = if (on) FontWeight.Medium else FontWeight.Normal,
                                        color = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                            Spacer(Modifier.height(16.dp))
                        }
                    }
                }
            ) {
                Box(Modifier.fillMaxSize()) {
                    D2Backdrop()
                    Column(Modifier.fillMaxSize()) {
                    D2TopBar(title) { scope.launch { drawer.open() } }
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        // snow sits behind the content, small enough to read as dust
                        if (Ui.winter) SnowOverlay()
                        AnimatedContent(
                            targetState = screen,
                            transitionSpec = {
                                val d = if (anim) 260 else 0
                                (fadeIn(tween(d)) + slideInVertically(tween(d)) { it / 22 })
                                    .togetherWith(fadeOut(tween(if (anim) 150 else 0)))
                            },
                            label = "screen"
                        ) { current ->
                            when (current) {
                                0 -> RulesListScreen(c, tick) { screen = 4 }
                                1 -> GamesScreen(c)
                                2 -> ReplacementsScreen(c)
                                3 -> TestScreen(c)
                                4 -> HistoryScreen(c)
                                5 -> StatsScreen(c)
                                6 -> SettingsScreen(c) { screen = it }
                                7 -> AutomationScreen(c)
                                8 -> AiScreen(c)
                                9 -> BackupScreen(c)
                                10 -> PlayTestScreen(c)
                                11 -> LeaderboardScreen(c)
                                12 -> HomeScreen(c, tick) { screen = it }
                                14 -> AppearanceScreen(c)
                                15 -> MineScreen(c)
                                16 -> DiagScreen(c) { screen = it }
                                17 -> CheckScreen(c)
                                18 -> BridgeScreen(c)
                                else -> AboutScreen()
                            }
                        }
                    }
                    }
                    Box(Modifier.align(Alignment.BottomCenter)) {
                        D2NavBar(screen, { screen = it }) { scope.launch { drawer.open() } }
                    }
                }
            }
        }
    }
}

@Composable
private fun d2Switch() = SwitchDefaults.colors(
    checkedThumbColor = Color.White,
    checkedTrackColor = MaterialTheme.colorScheme.primary,
    checkedBorderColor = Color.Transparent,
    uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
    uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant,
    uncheckedBorderColor = MaterialTheme.colorScheme.outline
)

@Composable
private fun TopBar(title: String, d2: Boolean, onMenu: () -> Unit, onMaster: (Boolean) -> Unit) {
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)) {
        Row(
            Modifier.fillMaxWidth().padding(start = 4.dp, end = 14.dp, top = 6.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onMenu) {
                Icon(Icons.Filled.Menu, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
            }
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                    color = MaterialTheme.colorScheme.onSurface)
                Text("REPLIX", fontSize = 9.sp, letterSpacing = 2.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Switch(Ui.masterOn, onMaster, colors = d2Switch())
                Text(
                    if (Ui.masterOn) tr("شغال", "on") else tr("مقفول", "off"),
                    fontSize = 9.sp,
                    color = if (Ui.masterOn) OkGreen else ErrRed
                )
            }
        }
        if (d2) Box(
            Modifier.fillMaxWidth().height(1.dp)
                .background(Brush.horizontalGradient(listOf(D2.MAG, D2.CY.copy(alpha = 0.85f), Color.Transparent)))
        ) else Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outline))
    }
}

@Composable
private fun BottomBar(screen: Int, anim: Boolean, onPick: (Int) -> Unit, onMore: () -> Unit) {
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outline))
        Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(vertical = 5.dp)) {
            val tabs = listOf(
                Triple(12, Icons.Filled.Home, tr("الرئيسية", "Home")),
                Triple(0, Icons.Filled.List, tr("القواعد", "Rules")),
                Triple(1, Icons.Filled.PlayArrow, tr("الألعاب", "Games")),
                Triple(4, Icons.Filled.DateRange, tr("السجل", "History"))
            )
            tabs.forEach { tab ->
                Tab(selected = screen == tab.first, icon = tab.second, label = tab.third, anim = anim) {
                    onPick(tab.first)
                }
            }
            Tab(selected = false, icon = Icons.Filled.Menu, label = tr("المزيد", "More"), anim = anim, onClick = onMore)
        }
    }
}

@Composable
private fun RowScope.Tab(selected: Boolean, icon: ImageVector, label: String, anim: Boolean, onClick: () -> Unit) {
    val tint by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(if (anim) 220 else 0), label = "tabTint")
    val pill by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.15f) else Color.Transparent,
        animationSpec = tween(if (anim) 220 else 0), label = "tabPill")
    Column(
        Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(vertical = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier.height(26.dp).width(44.dp).clip(RoundedCornerShape(50)).background(pill),
            contentAlignment = Alignment.Center
        ) { Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp)) }
        Text(label, fontSize = 10.sp, color = tint, maxLines = 1)
    }
}
