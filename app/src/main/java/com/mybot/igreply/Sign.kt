package com.mybot.igreply

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.security.MessageDigest

/**
 * The release certificate this app is signed with.
 *
 * A build signed with any other key is not ours: somebody unpacked, changed and re-signed
 * it. In that case the app refuses to run instead of quietly doing whatever the modified
 * copy says. Debug builds and anything the CI signs with the release key pass.
 */
object Sign {

    /**
     * SHA-256 of the release certificate. The key itself is not in this repository: CI signs
     * with it from an encrypted Actions secret.
     */
    private const val SHA256 = "1CD6F0F1E294E3DEA1A3A237E621756981808A53E881F8D957DFE87B9348B832"

    private fun debuggable(c: Context): Boolean =
        (c.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0

    /** True when this install is signed with a key that is not the release key. */
    fun refused(c: Context): Boolean = try {
        if (debuggable(c)) false else !signedWithReleaseKey(c)
    } catch (e: Throwable) {
        // if the package manager will not answer, do not brick the app over it
        false
    }

    private fun signedWithReleaseKey(c: Context): Boolean {
        val pm = c.packageManager
        val certs = if (Build.VERSION.SDK_INT >= 28) {
            pm.getPackageInfo(c.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
                .signingInfo?.apkContentsSigners
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(c.packageName, PackageManager.GET_SIGNATURES).signatures
        }
        if (certs.isNullOrEmpty()) return false
        val md = MessageDigest.getInstance("SHA-256")
        return certs.any { sig ->
            md.reset()
            md.digest(sig.toByteArray()).joinToString("") { "%02X".format(it) } == SHA256
        }
    }
}

/** The screen a re-signed copy gets instead of the app. */
@Composable
fun SignWall() {
    val c = LocalContext.current
    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().padding(28.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("⚠️", fontSize = 44.sp)
            Spacer(Modifier.height(16.dp))
            Text(
                "النسخة دي مش من إصدار Replix الرسمي",
                fontSize = 20.sp, textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(10.dp))
            Text(
                "توقيع التطبيق مختلف عن توقيع النسخة الأصلية، يعني حد فكّه وعدّل فيه. مش هشتغل عشان محتوى معدّل مش مسؤوليتي. نزّل النسخة الأصلية من صفحة الإصدارات.",
                fontSize = 14.sp, textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(14.dp))
            Text(
                "This copy was not signed by the Replix release key, so it is a modified build and it will not run. Download the official APK from the releases page.",
                fontSize = 13.sp, textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(22.dp))
            Button({ (c as? android.app.Activity)?.finish() }) {
                Text(tr("إغلاق", "Close"))
            }
        }
    }
}
