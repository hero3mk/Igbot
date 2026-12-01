package com.mybot.igreply

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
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
        setContent { ReplixApp(this, tick) }
    }
}

private val darkScheme = darkColorScheme(
    primary = Color(0xFF4F8CFF), onPrimary = Color.White, secondary = Color(0xFF3B82F6),
    background = Color(0xFF1B2430), onBackground = Color(0xFFF1F5F9),
    surface = Color(0xFF0E1116), onSurface = Color(0xFFF1F5F9),
    surfaceVariant = Color(0xFF0E1116), onSurfaceVariant = Color(0xFF9AA7B8),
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReplixApp(c: Context, tick: Int) {
    var lang by remember { mutableStateOf(Store.getS(c, "lang", "ar")) }
    var theme by remember { mutableStateOf(Store.getI(c, "theme", 0)) }
    var screen by remember { mutableStateOf(0) }
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    val items = listOf(
        Triple("📋", "القواعد", "Rules"),
        Triple("🔁", "استبدال الردود", "Answer Replacements"),
        Triple("🧪", "اختبار القواعد", "Test Your Rules"),
        Triple("🕘", "سجل الردود", "Reply History"),
        Triple("📊", "الإحصائيات", "Statistics"),
        Triple("⚙️", "الإعدادات", "Settings"),
        Triple("🤖", "الأتمتة", "Automation"),
        Triple("💾", "النسخ الاحتياطي والاستيراد", "Backup & Import"),
        Triple("ℹ️", "عن التطبيق", "About")
    )

    CompositionLocalProvider(
        LocalLang provides lang,
        LocalLayoutDirection provides (if (lang == "ar") LayoutDirection.Rtl else LayoutDirection.Ltr)
    ) {
        MaterialTheme(colorScheme = if (theme == 0) darkScheme else lightScheme) {
            ModalNavigationDrawer(
                drawerState = drawer,
                drawerContent = {
                    ModalDrawerSheet {
                        Text("Replix", fontSize = 26.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(16.dp, 20.dp, 16.dp, 0.dp))
                        Text("Smart Auto Reply Assistant • v1.0", style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(16.dp, 0.dp, 16.dp, 12.dp))
                        items.forEachIndexed { i, it ->
                            NavigationDrawerItem(
                                label = { Text(if (lang == "ar") it.second else it.third) },
                                icon = { Text(it.first) },
                                selected = screen == i,
                                onClick = { screen = i; scope.launch { drawer.close() } },
                                modifier = Modifier.padding(horizontal = 8.dp)
                            )
                        }
                    }
                }
            ) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Column(Modifier.fillMaxSize()) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            TextButton({ scope.launch { drawer.open() } }) { Text("☰", fontSize = 22.sp) }
                            Text(if (lang == "ar") items[screen].second else items[screen].third,
                                fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        }
                        Box(Modifier.weight(1f).fillMaxWidth()) {
                            when (screen) {
                                0 -> RulesListScreen(c)
                                1 -> ReplacementsScreen(c)
                                2 -> TestScreen(c)
                                3 -> HistoryScreen(c)
                                4 -> StatsScreen(c)
                                5 -> SettingsScreen(c, lang, theme,
                                    { lang = it; Store.setS(c, "lang", it) },
                                    { theme = it; Store.setI(c, "theme", it) })
                                6 -> AutomationScreen(c)
                                7 -> BackupScreen(c)
                                else -> AboutScreen()
                            }
                        }
                    }
                }
            }
        }
    }
}
