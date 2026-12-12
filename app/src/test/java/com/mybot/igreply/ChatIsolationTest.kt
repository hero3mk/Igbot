package com.mybot.igreply

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Several Instagram groups at once: each chat keeps its own game, its own language and its own
 * answers, for the same person, and a game event that carries no conversation id changes nothing.
 *
 * The identity here is the conversation id Android was given for the notification (its shortcut id),
 * not the notification key and not the chat title.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
class ChatIsolationTest {

    private lateinit var c: Context
    private val idA = "ig-chat-a"
    private val idB = "ig-chat-b"
    private val titleA = "group A"
    private val titleB = "group B"
    private val me = "Ali"

    @Before
    fun setUp() {
        c = ApplicationProvider.getApplicationContext()
        Store.setB(c, "enabled", true)
        Store.setB(c, "gamesOn", true)
        Loc.pick(c, "ar")   // the app in Arabic, so one chat picking English stands out
    }

    private fun send(chatId: String?, text: String, conv: String = titleA, who: String = me): String? =
        GameEngine.handle(c, who, text, conv, chatId)

    /** The state the old engine keeps, read straight out of its store. */
    private fun legacyState(chatId: String?, who: String = me): JSONObject? {
        val key = Store.gameKey(chatId, who) ?: return null
        return try { JSONObject(Store.getS(c, "replix_game_states_v2", "{}")).optJSONObject(key) } catch (e: Exception) { null }
    }

    @Test
    fun twoChatsKeepTwoGamesForTheSamePlayer() {
        assertNotNull(send(idA, "!hangman"))
        assertEquals("hangman", GameExtras.currentGame(c, idA, me))
        assertEquals("", GameExtras.currentGame(c, idB, me))

        assertNotNull(send(idB, "!riddle", titleB))

        assertEquals("hangman", GameExtras.currentGame(c, idA, me))
        assertEquals("riddle", GameExtras.currentGame(c, idB, me))
    }

    @Test
    fun twoGroupsWithTheSameTitleDoNotShareAGame() {
        // the title is not the identity: two chats that happen to be called the same stay apart
        send(idA, "!hangman", "Same Group")
        send(idB, "!riddle", "Same Group")

        assertEquals("hangman", GameExtras.currentGame(c, idA, me))
        assertEquals("riddle", GameExtras.currentGame(c, idB, me))
    }

    @Test
    fun aGameCommandWithoutAChatIdChangesNothing() {
        send(idA, "!hangman")
        val before = GameExtras.currentGame(c, idA, me)
        assertEquals("hangman", before)

        // the same player, a game command, no conversation id: refused, and nothing is stored
        val refusal = send(null, "!riddle")
        assertNotNull(refusal)
        assertEquals("hangman", GameExtras.currentGame(c, idA, me))
        assertEquals("", GameExtras.currentGame(c, null, me))
        assertEquals(null, legacyState(null))
    }

    @Test
    fun stoppingInOneChatLeavesTheOtherAlone() {
        send(idA, "!hangman")
        send(idB, "!riddle", titleB)

        send(idA, "!game stop")

        assertEquals("", GameExtras.currentGame(c, idA, me))
        assertEquals("riddle", GameExtras.currentGame(c, idB, me))
    }

    @Test
    fun theOlderGamesAreSeparateToo() {
        send(idA, "!guess")
        send(idB, "!guess", titleB)

        val a = legacyState(idA)
        val b = legacyState(idB)
        assertNotNull(a)
        assertNotNull(b)
        assertEquals("guess", a!!.optString("type"))
        assertEquals("guess", b!!.optString("type"))
    }

    @Test
    fun twoChatsPlayingAtTheSameTimeDoNotCross() {
        val errors = java.util.Collections.synchronizedList(ArrayList<String>())
        val threads = listOf(idA to "!hangman", idB to "!riddle").map { (chatId, start) ->
            Thread {
                repeat(40) {
                    try {
                        GameEngine.handle(c, me, start, "chat $chatId", chatId)
                        if (GameExtras.currentGame(c, chatId, me).isEmpty()) errors.add("$chatId lost its game")
                    } catch (e: Throwable) { errors.add("$chatId threw $e") }
                }
            }
        }
        threads.forEach { it.start() }
        threads.forEach { it.join() }

        assertTrue("cross-talk: $errors", errors.isEmpty())
        assertEquals("hangman", GameExtras.currentGame(c, idA, me))
        assertEquals("riddle", GameExtras.currentGame(c, idB, me))
    }

    @Test
    fun theReplyLanguageFollowsTheChat() {
        Lang.handle(c, titleA, "!lang en")

        val inA = send(idA, "!g", titleA).orEmpty()
        val inB = send(idB, "!g", titleB).orEmpty()

        assertTrue("A should answer in English: $inA", inA.contains("Games"))
        assertTrue("B should stay in Arabic: $inB", inB.contains("الألعاب"))
    }
}
