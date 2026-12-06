package com.mybot.igreply

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

/**
 * Renders the real screens to PNG on the JVM, so a change can be looked at before anyone
 * installs it. This is the app's own composables with the app's own fonts and colours;
 * nothing here redraws the design by hand.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "w411dp-h914dp-xxhdpi")
class ShotTest {

    @get:Rule
    val rule = createComposeRule()

    /** The snow animates forever, so the test would never see an idle frame. */
    @Before
    fun quiet() {
        Ui.winter = false
    }

    private fun save(name: String, bmp: Bitmap) {
        val dir = File("build/shots").apply { mkdirs() }
        FileOutputStream(File(dir, name)).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Composable
    private fun Frame(screen: Int, lang: String, rtl: Boolean, title: String, content: @Composable () -> Unit) {
        CompositionLocalProvider(
            LocalLang provides lang,
            LocalLayoutDirection provides if (rtl) androidx.compose.ui.unit.LayoutDirection.Rtl
            else androidx.compose.ui.unit.LayoutDirection.Ltr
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

    @Test
    fun homeEnglish() {
        val c = ApplicationProvider.getApplicationContext<Context>()
        rule.setContent {
            Frame(12, "en", false, "Home") { HomeScreen(c, 0) { _ -> } }
        }
        save("home-en.png", rule.onRoot().captureToImage().asAndroidBitmap())
    }

    @Test
    fun homeArabic() {
        val c = ApplicationProvider.getApplicationContext<Context>()
        rule.setContent {
            Frame(12, "ar", true, "الرئيسية") { HomeScreen(c, 0) { _ -> } }
        }
        save("home-ar.png", rule.onRoot().captureToImage().asAndroidBitmap())
    }

    @Test
    fun gamesEnglish() {
        val c = ApplicationProvider.getApplicationContext<Context>()
        rule.setContent {
            Frame(1, "en", false, "Games") { GamesScreen(c) }
        }
        save("games-en.png", rule.onRoot().captureToImage().asAndroidBitmap())
    }
}
