package com.mybot.igreply

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import android.view.View.MeasureSpec
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode
import java.io.File
import java.io.FileOutputStream
import java.time.Duration

/**
 * Renders the app's own composables to PNG on the JVM so a look change can be inspected
 * before anyone installs a build. The activity, the fonts and the drawing are the real
 * ones; nothing here redraws the design by hand.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
@Config(sdk = [33], qualifiers = "w411dp-h914dp-xxhdpi")
class ShotTest {

    @Composable
    private fun Frame(screen: Int, lang: String, rtl: Boolean, title: String, content: @Composable () -> Unit) {
        CompositionLocalProvider(
            LocalLang provides lang,
            LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr
        ) {
            ReplixTheme {
                Box(Modifier.fillMaxSize()) {
                    D2Backdrop()
                    Column(Modifier.fillMaxSize()) {
                        D2TopBar(title) { }
                        Box(Modifier.weight(1f).fillMaxWidth()) { content() }
                        if (!Ui.imePreview) D2NavBar(screen, { _ -> }, { })
                    }
                }
            }
        }
    }

    private fun render(name: String, content: @Composable () -> Unit) {
        Ui.winter = false
        Look.anim = false
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val view = ComposeView(activity).apply { setContent(content) }
        activity.setContentView(view)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(2))
        val w = view.width.takeIf { it > 0 } ?: activity.resources.displayMetrics.widthPixels
        val h = view.height.takeIf { it > 0 } ?: activity.resources.displayMetrics.heightPixels
        if (view.width == 0) {
            view.measure(
                MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY)
            )
            view.layout(0, 0, w, h)
        }
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bmp))
        val dir = File("build/shots").apply { mkdirs() }
        FileOutputStream(File(dir, name)).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        println("shot $name ${w}x$h -> ${File(dir, name).absolutePath}")
    }

    private fun ctx() = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()

    @Test
    fun homeEnglish() {
        val c = ctx()
        Loc.pick(c, "en")
        render("home-en.png") { Frame(12, "en", false, "Home") { HomeScreen(c, 0) { _ -> } } }
    }

    @Test
    fun homeArabic() {
        val c = ctx()
        Loc.pick(c, "ar")
        render("home-ar.png") { Frame(12, "ar", true, "الرئيسية") { HomeScreen(c, 0) { _ -> } } }
    }

    @Test
    fun settingsEnglish() {
        val c = ctx()
        Loc.pick(c, "en")
        render("settings-en.png") { Frame(6, "en", false, "Settings") { SettingsScreen(c) { _ -> } } }
    }

    @Test
    fun settingsArabic() {
        val c = ctx()
        Loc.pick(c, "ar")
        render("settings-ar.png") { Frame(6, "ar", true, "الإعدادات") { SettingsScreen(c) { _ -> } } }
    }

    /** The drawer open over a real screen, so the translucency is judged against what shows through. */
    private fun drawerOver(name: String, fallback: Boolean, lang: String = "ar") {
        val c = ctx()
        Loc.pick(c, lang)
        render(name) {
            CompositionLocalProvider(
                LocalLang provides lang,
                LocalLayoutDirection provides if (lang == "ar") LayoutDirection.Rtl else LayoutDirection.Ltr
            ) {
                ReplixTheme {
                    if (fallback) {
                        // what an Android 11 phone gets: no blur, so the panel has to carry it alone
                        ModalNavigationDrawer(
                            drawerState = rememberDrawerState(DrawerValue.Open),
                            scrimColor = Color.Black.copy(alpha = 0.6f),
                            drawerContent = { D2DrawerSheet(lang, appVersion(c), NAV_ITEMS, 6, false, 0.97f) { } }
                        ) {
                            Box(Modifier.fillMaxSize()) {
                                D2Backdrop()
                                Column(Modifier.fillMaxSize()) {
                                    D2TopBar(if (lang == "ar") "الإعدادات" else "Settings") { }
                                    Box(Modifier.weight(1f).fillMaxWidth()) { SettingsScreen(c) { _ -> } }
                                }
                            }
                        }
                    } else {
                        D2DrawerHost(rememberDrawerState(DrawerValue.Open), lang, appVersion(c), NAV_ITEMS, 6, false, { }) {
                            Box(Modifier.fillMaxSize()) {
                                D2Backdrop()
                                Column(Modifier.fillMaxSize()) {
                                    D2TopBar(if (lang == "ar") "الإعدادات" else "Settings") { }
                                    Box(Modifier.weight(1f).fillMaxWidth()) { SettingsScreen(c) { _ -> } }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    fun drawerArabic() = drawerOver("drawer-ar.png", false)

    @Test
    fun drawerNoBlur() = drawerOver("drawer-noblur.png", true)

    @Test
    fun drawerEnglish() = drawerOver("drawer-en.png", false, "en")

    /** Does this harness draw RenderEffect blur at all? Two copies of the same words, one blurred. */
    @Test
    fun blurProbe() {
        render("blur-probe.png") {
            ReplixTheme {
                Column(Modifier.fillMaxSize().padding(24.dp)) {
                    Text("Replix 2.8.7 sharp", fontSize = 28.sp, color = Color.White)
                    Spacer(Modifier.height(24.dp))
                    Text(
                        "Replix 2.8.7 blurred",
                        fontSize = 28.sp,
                        color = Color.White,
                        modifier = Modifier.blur(10.dp, BlurredEdgeTreatment.Unbounded)
                    )
                    Spacer(Modifier.height(24.dp))
                    Text("Replix 2.8.7 sharp", fontSize = 28.sp, color = Color.White)
                }
            }
        }
    }

    @Test
    fun aboutEnglish() {
        val c = ctx()
        Loc.pick(c, "en")
        render("about-en.png") { Frame(13, "en", false, "About") { AboutScreen() } }
    }

    @Test
    @Config(qualifiers = "w411dp-h2000dp-xxhdpi")
    fun aboutArabic() {
        val c = ctx()
        Loc.pick(c, "ar")
        render("about-ar.png") { Frame(13, "ar", true, "عن التطبيق") { AboutScreen() } }
    }

    @Test
    fun gamesEnglish() {
        val c = ctx()
        Loc.pick(c, "en")
        render("games-en.png") { Frame(1, "en", false, "Games") { GamesScreen(c) } }
    }

    /** The whole settings page on one tall sheet, so a removed section can be seen to be gone. */
    @Test
    @Config(qualifiers = "w411dp-h2600dp-xxhdpi")
    fun settingsAll() {
        val c = ctx()
        Loc.pick(c, "ar")
        render("settings-all.png") { Frame(6, "ar", true, "الإعدادات") { SettingsScreen(c) { _ -> } } }
    }

    @Test
    @Config(qualifiers = "w411dp-h3000dp-xxhdpi")
    fun gamesAll() {
        val c = ctx()
        Loc.pick(c, "ar")
        render("games-all.png") { Frame(1, "ar", true, "الألعاب") { GamesScreen(c) } }
    }

    @Test
    fun gamesArabic() {
        val c = ctx()
        Loc.pick(c, "ar")
        render("games-ar.png") { Frame(1, "ar", true, "الألعاب") { GamesScreen(c) } }
    }

    /** The games test screen as it opens: the bar has its own row and nothing sits under it. */
    @Test
    fun playtestArabic() {
        val c = ctx()
        Loc.pick(c, "ar")
        Ui.imePreview = false
        render("playtest-ar.png") { Frame(10, "ar", true, "تجربة الألعاب") { PlayTestScreen(c) } }
    }

    /** The same screen in English, for the README's play-test row. */
    @Test
    fun playtestEnglish() {
        val c = ctx()
        Loc.pick(c, "en")
        Ui.imePreview = false
        render("playtest-en.png") { Frame(10, "en", false, "Play test") { PlayTestScreen(c) } }
    }

    /**
     * The same screen with the keyboard up. The harness has no keyboard, so the app is given the
     * height above a keyboard block and the shell is told the IME is open: that is what the phone
     * does when it shrinks the window for the keyboard.
     */
    @Test
    fun playtestKeyboardArabic() {
        val c = ctx()
        Loc.pick(c, "ar")
        Ui.imePreview = true
        render("playtest-keyboard-ar.png") {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    Frame(10, "ar", true, "تجربة الألعاب") { PlayTestScreen(c) }
                }
                Keyboard(300.dp)
            }
        }
        Ui.imePreview = false
    }

    /** A plain keyboard block, so the picture shows exactly where the keys start. */
    @Composable
    private fun Keyboard(h: Dp) {
        Column(
            Modifier.fillMaxWidth().height(h).background(Color(0xFF15151A)).padding(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            repeat(4) { r ->
                Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    repeat(if (r == 3) 7 else 10) {
                        Box(
                            Modifier.weight(1f).fillMaxHeight()
                                .clip(RoundedCornerShape(6.dp)).background(Color(0xFF2C2C34))
                        )
                    }
                }
            }
        }
    }

    /** The light look, to check the other theme still reads right. */
    @Test
    fun homeLightEnglish() {
        val c = ctx()
        Loc.pick(c, "en")
        Look.mode = 1
        render("home-light-en.png") { Frame(12, "en", false, "Home") { HomeScreen(c, 0) { _ -> } } }
        Look.mode = 0
    }
}
