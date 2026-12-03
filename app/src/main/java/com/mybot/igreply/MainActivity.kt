package com.mybot.igreply

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var tick by mutableIntStateOf(0)

    override fun onResume() { super.onResume(); tick++ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Ui.masterOn = Store.getB(this, "enabled", true)
        Ui.winter = Store.getB(this, "winter", true)
        setContent { ReplixApp(this, tick) }
    }
}

private val darkScheme = darkColorScheme(
    primary = Color(0xFF4F8CFF), onPrimary = Color.White, secondary = Color(0xFF3B82F6),
    background = Color(0xFF05080C), onBackground = Color(0xFFF1F5F9),
    surface = Color(0xFF000000), onSurface = Color(0xFFF1F5F9),
    surfaceVariant = Color(0xFF000000), onSurfaceVariant = Color(0xFF9AA7B8),
    outline = Color(0xFF3A4555), error = ErrRed,
    secondaryContainer = Color(0xFF243B63), onSecondaryContainer = Color.White
)

private val lightScheme = lightColorScheme(
    primary = Color(0xFF2563EB), onPrimary = Color.White, secondary = Color(0xFF3B82F6),
    background = Color(0xFFF1F5F9), onBackground = Color(0xFF0F172A),
    surface = Color.White, onSurface = Color(0xFF0F172A),
    surfaceVariant = Color.White, onSurfaceVariant = Color(0xFF64748B),
    outline = Color(0xFFCBD5E1), error = ErrRed,
    secondaryContainer = Color(0xFFDBEAFE), onSecondaryContainer = Color(0xFF0F172A)
)

// smaller text everywhere so more fits on the screen
private val compactType = Typography(
    bodyLarge = TextStyle(fontSize = 14.sp, lineHeight = 19.sp),
    bodyMedium = TextStyle(fontSize = 13.sp, lineHeight = 18.sp),
    bodySmall = TextStyle(fontSize = 11.sp, lineHeight = 15.sp),
    titleMedium = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium),
    labelLarge = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReplixApp(c: Context, tick: Int) {
    var lang by remember { mutableStateOf(Store.getS(c, "lang", "ar")) }
    var theme by remember { mutableStateOf(Store.getI(c, "theme", 0)) }
    var screen by remember { mutableStateOf(12) }
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val dark = theme == 0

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
        Triple("ℹ️", "عن التطبيق", "About")
    )

    CompositionLocalProvider(
        LocalLang provides lang,
        LocalLayoutDirection provides (if (lang == "ar") LayoutDirection.Rtl else LayoutDirection.Ltr)
    ) {
        MaterialTheme(colorScheme = if (dark) darkScheme else lightScheme, typography = compactType) {
            ModalNavigationDrawer(
                drawerState = drawer,
                drawerContent = {
                    ModalDrawerSheet(Modifier.width(250.dp)) {
                        Column(Modifier.verticalScroll(rememberScrollState())) {
                            Text(if (Ui.winter) "Replix ❄️" else "Replix", fontSize = 22.sp, fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(16.dp, 14.dp, 16.dp, 0.dp))
                            Text("Smart Auto Reply Assistant • v2.0", style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp, 0.dp, 16.dp, 8.dp))
                            items.forEachIndexed { i, it ->
                                Row(
                                    Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 1.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (screen == i) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
                                        .clickable { screen = i; scope.launch { drawer.close() } }
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(it.first, fontSize = 15.sp)
                                    Spacer(Modifier.width(10.dp))
                                    Text(if (lang == "ar") it.second else it.third, fontSize = 14.sp)
                                }
                            }
                        }
                    }
                }
            ) {
                val winterBg = Brush.verticalGradient(
                    if (dark) listOf(Color(0xFF05080C), Color(0xFF0B2236)) else listOf(Color(0xFFF1F5F9), Color(0xFFD7E8F8))
                )
                Column(Modifier.fillMaxSize().then(
                    if (Ui.winter) Modifier.background(winterBg) else Modifier.background(MaterialTheme.colorScheme.background)
                )) {
                    val bar = Brush.horizontalGradient(
                        if (Ui.winter) listOf(Color(0xFF8B1E2D), Color(0xFF1F6B45))
                        else if (dark) listOf(Color(0xFF2A3947), Color(0xFF46607A)) else listOf(Color(0xFF2F5F96), Color(0xFF5B8FC9))
                    )
                    Row(
                        Modifier.fillMaxWidth().background(bar).padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton({ scope.launch { drawer.open() } }) { Text("☰", fontSize = 22.sp, color = Color.White) }
                        Text(
                            (if (Ui.winter) "🎄 " else "") + (if (lang == "ar") items[screen].second else items[screen].third),
                            Modifier.weight(1f), color = Color.White, fontSize = 18.sp,
                            fontWeight = FontWeight.Bold, maxLines = 1
                        )
                        Switch(Ui.masterOn, { Ui.masterOn = it; Store.setB(c, "enabled", it) })
                    }
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        Crossfade(targetState = screen, animationSpec = tween(250), label = "screen") { current ->
                            when (current) {
                                0 -> RulesListScreen(c, tick) { screen = 4 }
                                1 -> GamesScreen(c)
                                2 -> ReplacementsScreen(c)
                                3 -> TestScreen(c)
                                4 -> HistoryScreen(c)
                                5 -> StatsScreen(c)
                                6 -> SettingsScreen(c, lang, theme,
                                    { lang = it; Store.setS(c, "lang", it) },
                                    { theme = it; Store.setI(c, "theme", it) })
                                7 -> AutomationScreen(c)
                                8 -> AiScreen(c)
                                9 -> BackupScreen(c)
                                10 -> PlayTestScreen(c)
                                11 -> LeaderboardScreen(c)
                                12 -> HomeScreen(c, tick) { screen = it }
                                else -> AboutScreen()
                            }
                        }
                        if (Ui.winter) SnowOverlay()
                    }
                    NavigationBar {
                        val tabs = listOf(Triple(12, "🏠", tr("الرئيسية", "Home")), Triple(0, "📋", tr("القواعد", "Rules")),
                            Triple(1, "🎮", tr("الألعاب", "Games")), Triple(4, "🕘", tr("السجل", "History")))
                        tabs.forEach { tab ->
                            NavigationBarItem(selected = screen == tab.first, onClick = { screen = tab.first },
                                icon = { Text(tab.second, fontSize = 18.sp) }, label = { Text(tab.third, fontSize = 11.sp) })
                        }
                        NavigationBarItem(selected = false, onClick = { scope.launch { drawer.open() } },
                            icon = { Text("☰", fontSize = 18.sp) }, label = { Text(tr("المزيد", "More"), fontSize = 11.sp) })
                    }
                }
            }
        }
    }
}
