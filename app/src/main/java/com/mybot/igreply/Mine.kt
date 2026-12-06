package com.mybot.igreply

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject

/**
 * Content the owner writes himself from inside the app: his own quiz questions
 * and his own commands with fixed answers. Stored on the phone, nothing sent anywhere.
 */
object Mine {
    private const val QA = "mine_qa_v1"
    private const val CMD = "mine_cmd_v1"
    private const val STATE = "mine_state_v1"

    private fun lang(c: Context) = Lang.code(c)
    private fun t(c: Context, ar: String, en: String) = BotLoc.t(c, ar, en)
    private fun tf(c: Context, ar: String, en: String, vararg a: Any) = BotLoc.f(c, ar, en, *a)

    data class Qa(val q: String, val a: String)
    data class Cmd(val cmd: String, val reply: String)

    private fun readQa(c: Context): JSONArray = try { JSONArray(Store.getS(c, QA, "[]")) } catch (e: Exception) { JSONArray() }
    private fun readCmd(c: Context): JSONArray = try { JSONArray(Store.getS(c, CMD, "[]")) } catch (e: Exception) { JSONArray() }

    fun qaList(c: Context): List<Qa> = readQa(c).let { a -> (0 until a.length()).mapNotNull { i -> a.optJSONObject(i)?.let { Qa(it.optString("q"), it.optString("a")) } } }
    fun cmdList(c: Context): List<Cmd> = readCmd(c).let { a -> (0 until a.length()).mapNotNull { i -> a.optJSONObject(i)?.let { Cmd(it.optString("c"), it.optString("r")) } } }

    fun saveQa(c: Context, list: List<Qa>) {
        val a = JSONArray()
        list.forEach { if (it.q.isNotBlank() && it.a.isNotBlank()) a.put(JSONObject().put("q", it.q.trim()).put("a", it.a.trim())) }
        Store.setS(c, QA, a.toString())
    }

    fun saveCmd(c: Context, list: List<Cmd>) {
        val a = JSONArray()
        list.forEach {
            val cmd = it.cmd.trim().let { v -> if (v.isEmpty()) v else if (v.startsWith("!")) v else "!$v" }
            if (cmd.length > 1 && it.reply.isNotBlank()) a.put(JSONObject().put("c", cmd).put("r", it.reply.trim()))
        }
        Store.setS(c, CMD, a.toString())
    }

    private fun norm(s: String) = s.trim().lowercase()
        .replace("أ", "ا").replace("إ", "ا").replace("آ", "ا").replace("ة", "ه").replace("ى", "ي")

    val commands = setOf("!myquiz", "!my", "!mycontent")
    fun isCmd(cmd: String) = cmd in commands

    private fun myPage(c: Context): String = block(
        t(c, "✍️ محتواي", "✍️ My content"),
        tf(c, "• أسئلتي: ${qaList(c).size}", "• My questions: %1", qaList(c).size),
        tf(c, "• أوامري: ${cmdList(c).size}", "• My commands: %1", cmdList(c).size),
        "",
        t(c, "تضيفهم من التطبيق: القايمة ← محتواي.", "Add them in the app: menu → My content."),
        t(c, "أسئلتك بتشتغل مع ", "Your questions run with ") + cmd("!myquiz"),
        t(c, "أوامرك بترد بالرد اللي كتبته على طول.", "Your commands answer with the reply you wrote.")
    )

    fun handle(c: Context, sender: String, conv: String, message: String): String? {
        val text = message.trim()
        if (text.isEmpty()) return null
        val low = text.lowercase()

        // a custom command wins over everything else with the same text
        if (low.startsWith("!")) {
            cmdList(c).firstOrNull { it.cmd.lowercase() == low }?.let { return it.reply }
        }
        if (low == "!my" || low == "!mycontent") return myPage(c)

        val states = try { JSONObject(Store.getS(c, STATE, "{}")) } catch (e: Exception) { JSONObject() }
        if (low == "!myquiz") {
            val list = qaList(c)
            if (list.isEmpty()) return t(c, "لسه مفيش أسئلة. ضيفها من التطبيق: القايمة ← محتواي.",
                "No questions yet. Add them in the app: menu → My content.")
            val i = kotlin.random.Random.nextInt(list.size)
            states.put(sender, JSONObject().put("i", i).put("q", list[i].q).put("a", list[i].a))
            Store.setS(c, STATE, states.toString())
            return tf(c, "✍️ سؤالك رقم ${i + 1}:", "✍️ Your question %1:", i + 1) + "\n\n" + list[i].q + "\n\n" +
                t(c, "ابعت إجابتك.", "Send your answer.")
        }

        val st = states.optJSONObject(sender) ?: return null
        if (low.startsWith("!")) { states.remove(sender); Store.setS(c, STATE, states.toString()); return null }
        val ok = norm(text) == norm(st.optString("a"))
        states.remove(sender)
        Store.setS(c, STATE, states.toString())
        return if (ok) {
            GameEngine.addScore(c, sender, 1)
            t(c, "✅ صح! +1 نقطة.", "✅ Correct! +1 point.")
        } else tf(c, "❌ الإجابة كانت: ${st.optString("a")}", "❌ The answer was: %1", st.optString("a"))
    }
}

// ============================ My content screen ============================
@Composable
fun MineScreen(c: Context) {
    var qa by remember { mutableStateOf(Mine.qaList(c)) }
    var cmds by remember { mutableStateOf(Mine.cmdList(c)) }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            AppCard {
                Title(tr("✍️ محتواي", "✍️ My content"))
                Hint(tr("اكتب أسئلتك وأوامرك بنفسك. بتشتغل في الدايركت زي أي لعبة، وكل حاجة على التليفون.",
                    "Write your own questions and commands. They work in DMs like any game, all stored on this phone."))
                Text(tr("أسئلتك: ", "Your questions: ") + cmd("!myquiz"))
                Text(tr("كل أمر تكتبه بيرد بالرد بتاعه.", "Each command you write answers with its reply."))
            }
        }
        item { Title(tr("أسئلتي", "My questions")) }
        itemsIndexed(qa) { i, row ->
            AppCard {
                OutlinedTextField(row.q, { v -> qa = qa.toMutableList().also { it[i] = row.copy(q = v) }; Mine.saveQa(c, qa) },
                    Modifier.fillMaxWidth(), label = { Text(tr("السؤال", "Question")) })
                OutlinedTextField(row.a, { v -> qa = qa.toMutableList().also { it[i] = row.copy(a = v) }; Mine.saveQa(c, qa) },
                    Modifier.fillMaxWidth(), label = { Text(tr("الإجابة", "Answer")) }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("بتتحفظ لوحدها", "Saves itself"), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton({ qa = qa.filterIndexed { j, _ -> j != i }; Mine.saveQa(c, qa) }) { Text("✕") }
                }
            }
        }
        item {
            Button({ qa = qa + Mine.Qa("", ""); Mine.saveQa(c, qa) }) { Text("+ " + tr("سؤال جديد", "New question")) }
        }
        item { Title(tr("أوامري", "My commands")) }
        itemsIndexed(cmds) { i, row ->
            AppCard {
                OutlinedTextField(row.cmd, { v -> cmds = cmds.toMutableList().also { it[i] = row.copy(cmd = v) }; Mine.saveCmd(c, cmds) },
                    Modifier.fillMaxWidth(), label = { Text(tr("الأمر", "Command")) }, singleLine = true)
                OutlinedTextField(row.reply, { v -> cmds = cmds.toMutableList().also { it[i] = row.copy(reply = v) }; Mine.saveCmd(c, cmds) },
                    Modifier.fillMaxWidth(), label = { Text(tr("الرد", "Reply")) })
                TextButton({ cmds = cmds.filterIndexed { j, _ -> j != i }; Mine.saveCmd(c, cmds) }) { Text("✕ " + tr("مسح", "Delete")) }
            }
        }
        item {
            Button({ cmds = cmds + Mine.Cmd("!", ""); Mine.saveCmd(c, cmds) }) { Text("+ " + tr("أمر جديد", "New command")) }
        }
        item {
            AppCard {
                Hint(tr("اكتب الأمر بالعلامة ! في الأول، زي !صباح.", "Start the command with ! like !morning."))
            }
        }
    }
}
