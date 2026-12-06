package com.mybot.igreply

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import android.view.View.MeasureSpec
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalLayoutDirection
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
                    }
                    Box(Modifier.align(Alignment.BottomCenter)) {
                        D2NavBar(screen, { _ -> }, { })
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
    fun gamesEnglish() {
        val c = ctx()
        Loc.pick(c, "en")
        render("games-en.png") { Frame(1, "en", false, "Games") { GamesScreen(c) } }
    }

    @Test
    fun gamesArabic() {
        val c = ctx()
        Loc.pick(c, "ar")
        render("games-ar.png") { Frame(1, "ar", true, "الألعاب") { GamesScreen(c) } }
    }
}
