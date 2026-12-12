package com.mybot.igreply

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private data class Msg(val mine: Boolean, val text: String)

/** Type the same commands you would send on Instagram and see the bot answer. Nothing is sent anywhere. */
@Composable
fun PlayTestScreen(c: Context) {
    var player by remember { mutableStateOf("Me") }
    var input by remember { mutableStateOf("") }
    val msgs = remember { mutableStateListOf<Msg>() }
    val listState = rememberLazyListState()
    // one command per chip, no repeats, same order as the printed cheat sheet
    val quick = listOf("!g", "!gs", "!gg", "!gq", "!gt", "!gp", "!s", "!l", "!h",
        "!gu", "!hm", "!rd", "!hl", "!bj", "!ro", "!pr", "!tp", "!dy", "!fc")

    val noReply = tr("(مفيش رد: ده مش أمر لعبة ومفيش لعبة شغالة)", "(no reply: not a game command and no game is running)")
    fun send(text: String) {
        val t = text.trim()
        if (t.isEmpty()) return
        msgs.add(Msg(true, t))
        val reply = try { GameEngine.handle(c, player.trim().ifEmpty { "Me" }, t, "playtest", "playtest:" + player.trim().ifEmpty { "Me" }) } catch (e: Exception) { "⚠️ " + (e.message ?: "error") }
        msgs.add(Msg(false, if (reply != null) bidiFix(reply) else noReply))
    }

    LaunchedEffect(msgs.size) { if (msgs.isNotEmpty()) listState.animateScrollToItem(msgs.size - 1) }

    Column(Modifier.fillMaxSize().padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AppCard {
            Title(tr("تجربة الألعاب جوه التطبيق", "Play-test inside the app"))
            Hint(tr("اكتب نفس الأوامر اللي هتبعتها على إنستجرام. غيّر اسم اللاعب عشان تجرب المافيا والمسابقة بأكتر من لاعب.",
                "Type the same commands you would send on Instagram. Change the player name to test Mafia and the party quiz with several players."))
            OutlinedTextField(player, { player = it }, Modifier.fillMaxWidth(), singleLine = true,
                label = { Text(tr("اسم اللاعب", "Player name")) })
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            quick.forEach { q -> Pill(cmd(q), false) { send(q) } }
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = listState, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            itemsIndexed(msgs) { _, m ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = if (m.mine) Arrangement.End else Arrangement.Start) {
                    Box(
                        Modifier.widthIn(max = 300.dp).clip(RoundedCornerShape(16.dp))
                            .background(if (m.mine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer)
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(bidiFix(m.text), fontSize = 13.sp,
                            color = if (m.mine) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer)
                    }
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            // a command field is Latin: keep it LTR so "!g" can never flip to "g!"
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                OutlinedTextField(input, { input = it }, Modifier.weight(1f), singleLine = true,
                    placeholder = { Text("!g") })
            }
            Button({ send(input); input = "" }) { Text(tr("إرسال", "Send")) }
        }
    }
}

@Composable
fun LeaderboardScreen(c: Context) {
    var tick by remember { mutableStateOf(0) }
    val rows = remember(tick) { GameExtras.allScores(c).entries.sortedByDescending { it.value } }
    val medals = listOf("🥇", "🥈", "🥉")
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            AppCard {
                Title(tr("المتصدرين 🏆", "Leaderboard 🏆"))
                Hint(tr("النقاط محفوظة على الموبايل ده بس. الاسم هو اسم الحساب في إنستجرام.", "Points are stored on this phone only. Names are the Instagram display names."))
                OutlinedButton({ tick++ }) { Text(tr("تحديث", "Refresh")) }
            }
        }
        if (rows.isEmpty()) {
            item { AppCard { Text(tr("لسه مفيش نقاط. العب أي لعبة وهتظهر هنا.", "No points yet. Play any game and it shows up here.")) } }
        }
        itemsIndexed(rows) { i, e ->
            val lvl = GameExtras.level(e.value)
            AppCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(medals.getOrElse(i) { "${i + 1}" }, fontSize = 20.sp, modifier = Modifier.width(40.dp))
                    Column(Modifier.weight(1f)) {
                        Text(e.key, fontWeight = FontWeight.SemiBold)
                        Hint("Lv $lvl • " + GameExtras.title(c, lvl))
                    }
                    Text("${e.value}", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                }
            }
        }
    }
}
