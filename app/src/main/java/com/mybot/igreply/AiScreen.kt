package com.mybot.igreply

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun AiScreen(c: Context) {
    val scope = rememberCoroutineScope()
    var on by remember { mutableStateOf(Store.getB(c, "aiOn", false)) }
    var provider by remember { mutableStateOf(Store.getS(c, "aiProvider", "gemini")) }
    var gKey by remember { mutableStateOf(Store.getS(c, "geminiKey", "")) }
    var gModel by remember { mutableStateOf(Store.getS(c, "geminiModel", Ai.DEF_GEMINI)) }
    var oKey by remember { mutableStateOf(Store.getS(c, "openaiKey", "")) }
    var oModel by remember { mutableStateOf(Store.getS(c, "openaiModel", Ai.DEF_OPENAI)) }
    var system by remember { mutableStateOf(Store.getS(c, "aiSystem", Ai.DEF_SYSTEM)) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var models by remember { mutableStateOf<List<String>>(emptyList()) }
    var modelsFor by remember { mutableStateOf("") }
    var testMsg by remember { mutableStateOf("") }
    var testOut by remember { mutableStateOf("") }

    val isAr = LocalLang.current == "ar"
    fun errText(code: String): String = when (code) {
        "AI_NO_KEY" -> if (isAr) "مفتاح الذكاء الاصطناعي مش مكتوب" else "AI API key is missing"
        "AI_LIMIT" -> if (isAr) "وصلت للحد اليومي للردود الذكية" else "Daily AI reply limit reached"
        "AI_EMPTY" -> if (isAr) "الذكاء الاصطناعي رجّع رد فاضي" else "The AI returned an empty reply"
        else -> code
    }

    val okTxt = tr("الاتصال شغّال ✓", "Connection works ✓")
    val noKey = tr("اكتب المفتاح الأول.", "Enter the API key first.")

    fun check(p: String) {
        val key = (if (p == "gemini") gKey else oKey).trim()
        if (key.isEmpty()) { status = noKey; return }
        busy = true
        status = ""
        scope.launch {
            val r = withContext(Dispatchers.IO) { Ai.listModels(p, key) }
            busy = false
            if (r.ok) { models = r.models; modelsFor = p; status = okTxt + " (${r.models.size})" }
            else status = "✗ " + errText(r.error)
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AppCard {
            Title(tr("الرد الذكي", "Smart reply"))
            SwitchRow(tr("رد بالذكاء الاصطناعي على أي رسالة مالهاش قاعدة", "AI reply to any message that matches no rule"), on) {
                on = it; Store.setB(c, "aiOn", it)
            }
            Hint(tr("القواعد ليها الأولوية. لو مفيش قاعدة مطابقة، الذكاء الاصطناعي هو اللي يرد.",
                "Rules come first. If no rule matches, the AI replies."))
            Hint(tr("⚠ نص الرسائل بيتبعت للشركة اللي بتختارها، والاستخدام ممكن يتحاسب عليه من حسابك عندها.",
                "⚠ Message text is sent to the provider you choose, and usage may be billed to your account there."))
        }

        AppCard {
            Title(tr("المزوّد", "Provider"))
            RadioRow("Google Gemini", provider == "gemini") { provider = "gemini"; Store.setS(c, "aiProvider", "gemini") }
            RadioRow("OpenAI ChatGPT", provider == "openai") { provider = "openai"; Store.setS(c, "aiProvider", "openai") }
        }

        AppCard {
            Title("Google Gemini")
            OutlinedTextField(gKey, { gKey = it; Store.setS(c, "geminiKey", it.trim()) }, Modifier.fillMaxWidth(),
                singleLine = true, visualTransformation = PasswordVisualTransformation(),
                label = { Text("API Key") })
            OutlinedTextField(gModel, { gModel = it; Store.setS(c, "geminiModel", it.trim()) }, Modifier.fillMaxWidth(),
                singleLine = true, label = { Text(tr("اسم النموذج", "Model name")) })
            Button({ check("gemini") }, enabled = !busy) { Text(tr("اختبار الاتصال وتحميل النماذج", "Test connection & load models")) }
        }

        AppCard {
            Title("OpenAI ChatGPT")
            OutlinedTextField(oKey, { oKey = it; Store.setS(c, "openaiKey", it.trim()) }, Modifier.fillMaxWidth(),
                singleLine = true, visualTransformation = PasswordVisualTransformation(),
                label = { Text("API Key") })
            OutlinedTextField(oModel, { oModel = it; Store.setS(c, "openaiModel", it.trim()) }, Modifier.fillMaxWidth(),
                singleLine = true, label = { Text(tr("اسم النموذج", "Model name")) })
            Button({ check("openai") }, enabled = !busy) { Text(tr("اختبار الاتصال وتحميل النماذج", "Test connection & load models")) }
        }

        if (status.isNotEmpty()) Text(status, color = if (status.startsWith("✗")) ErrRed else OkGreen)
        if (models.isNotEmpty()) {
            AppCard {
                Title(tr("اضغط على نموذج لاختياره", "Tap a model to use it") + " (" + modelsFor + ")")
                models.take(30).forEach { m ->
                    Text(m, Modifier.fillMaxWidth().clickable {
                        if (modelsFor == "gemini") { gModel = m; Store.setS(c, "geminiModel", m) }
                        else { oModel = m; Store.setS(c, "openaiModel", m) }
                    }.padding(vertical = 6.dp), fontSize = 13.sp)
                }
            }
        }

        AppCard {
            Title(tr("الشخصية والتعليمات", "Personality & instructions"))
            OutlinedTextField(system, { system = it; Store.setS(c, "aiSystem", it) }, Modifier.fillMaxWidth(),
                label = { Text(tr("تعليمات الذكاء الاصطناعي", "System instructions")) })
            TextButton({ system = Ai.DEF_SYSTEM; Store.setS(c, "aiSystem", Ai.DEF_SYSTEM) }) {
                Text(tr("استرجاع الافتراضي", "Restore default"))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumField(tr("أقصى طول للرد (حروف)", "Max reply length"), Store.getI(c, "aiMaxChars", 400), Modifier.weight(1f)) {
                    Store.setI(c, "aiMaxChars", it)
                }
                NumField(tr("عدد رسائل الذاكرة", "Memory messages"), Store.getI(c, "aiHistory", 6), Modifier.weight(1f)) {
                    Store.setI(c, "aiHistory", it)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumField(tr("الحد اليومي للردود الذكية", "Daily AI reply limit"), Store.getI(c, "aiDaily", 200), Modifier.weight(1f)) {
                    Store.setI(c, "aiDaily", it)
                }
                NumField(tr("التأخير (ثواني)", "Delay (seconds)"), Store.getI(c, "aiDelay", 2), Modifier.weight(1f)) {
                    Store.setI(c, "aiDelay", it)
                }
            }
            Hint(tr("الذاكرة بتتمسح لما التطبيق يتقفل. الحد اليومي بيحميك من التكلفة العالية.",
                "Memory is cleared when the app restarts. The daily limit protects you from high costs."))
        }

        AppCard {
            Title(tr("جرّب الرد الذكي", "Try the AI"))
            OutlinedTextField(testMsg, { testMsg = it }, Modifier.fillMaxWidth(),
                label = { Text(tr("اكتب رسالة", "Type a message")) })
            Button({
                if (testMsg.isNotBlank()) {
                    busy = true
                    testOut = ""
                    val m = testMsg
                    scope.launch {
                        val r = withContext(Dispatchers.IO) { Ai.chat(c, "test-user", m, false) }
                        busy = false
                        testOut = if (r.ok) r.text else "✗ " + errText(r.error)
                    }
                }
            }, enabled = !busy) { Text(tr("إرسال", "Send")) }
            if (busy) Hint(tr("جاري الاتصال...", "Connecting..."))
            if (testOut.isNotEmpty()) Text(testOut, color = if (testOut.startsWith("✗")) ErrRed else Color.Unspecified)
        }
    }
}
