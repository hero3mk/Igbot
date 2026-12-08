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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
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
        // edge to edge: the app's own backdrop runs behind the status bar and the gesture bar,
        // so no grey system strip sits above the app and no black one below it
        WindowCompat.setDecorFitsSystemWindows(window, false)
        @Suppress("DEPRECATION")
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        @Suppress("DEPRECATION")
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            // stops the system painting its own scrim behind the gesture bar
            window.isNavigationBarContrastEnforced = false
        }
        // the theme's window background is light; the app is dark, so paint it dark from the first frame
        window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(0xFF0A0910.toInt()))
        // a build signed with another key is not ours: show why instead of running it
        if (Sign.refused(this)) { setContent { ReplixTheme { SignWall() } }; return }
        // one-time: anything still stored as plain text becomes AES-GCM ciphertext
        Sec.migrate(this)
        Store.purgeDev(this)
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
    // the keyboard is open: the shell lifts above it and the floating bar steps aside, so the
    // field being typed into always ends up directly above the keyboard instead of under the bar
    val ime = Ui.imePreview || WindowInsets.ime.getBottom(LocalDensity.current) > 0

    val items = NAV_ITEMS
    val title = if (lang == "ar") items[screen].second else items[screen].third

    CompositionLocalProvider(
        LocalLang provides lang,
        LocalLayoutDirection provides (if (Loc.isRtl(lang)) LayoutDirection.Rtl else LayoutDirection.Ltr)
    ) {
        ReplixTheme {
            D2DrawerHost(drawer, lang, appVersion(c), items, screen, anim, { pick ->
                screen = pick
                scope.launch { drawer.close() }
            }) {
                Box(Modifier.fillMaxSize()) {
                    D2Backdrop()
                    Column(Modifier.fillMaxSize().imePadding()) {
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
                    // the bar is part of the column, not an overlay over it: it can never sit on
                    // top of a screen's content, and while the keyboard is up it makes room
                    if (!ime) D2NavBar(screen, { screen = it }) { scope.launch { drawer.open() } }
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
