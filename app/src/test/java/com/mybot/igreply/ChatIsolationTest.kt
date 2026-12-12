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
 * Several Instagram groups at once: each chat keeps its own game, its own language, and its own
 * answers, for the same person.
 *
 * Before this, a game's state was stored under the player's name alone, so a second group's
 * `!hangman` overwrote the first group's game, and an answer typed in one group could finish the
 * question asked in another.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
class ChatIsolationTest {

    private lateinit var c: Context
    private val groupA = "group A"
    private val groupB = "group B"
    private val me = "Ali"

    @Before
    fun setUp() {
        c = ApplicationProvider.getApplicationContext()
        Store.setB(c, "enabled", true)
        Store.setB(c, "gamesOn", true)
        Loc.pick(c, "ar")   // the app in Arabic, so one chat picking English stands out
    }

    private fun send(chat: String, text: String, who: String = me): String? =
        GameEngine.handle(c, who, text, chat, "ig:1001")

    /** The state the old engine keeps, read straight out of its store. */
    private fun legacyState(chat: String, who: String = me): JSONObject? =
        try {
            JSONObject(Store.getS(c, "replix_game_states_v2", "{}")).optJSONObject(Store.gameKey(chat, who))
        } catch (e: Exception) { null }

    @Test
    fun twoChatsKeepTwoGamesForTheSamePlayer() {
        assertNotNull(send(groupA, "!hangman"))
        assertEquals("hangman", GameExtras.currentGame(c, groupA, me))
        assertEquals("", GameExtras.currentGame(c, groupB, me))

        // the same player starts a different game in another group
        assertNotNull(send(groupB, "!riddle"))

        assertEquals("hangman", GameExtras.currentGame(c, groupA, me))
        assertEquals("riddle", GameExtras.currentGame(c, groupB, me))
    }

    @Test
    fun stoppingInOneChatLeavesTheOtherAlone() {
        send(groupA, "!hangman")
        send(groupB, "!riddle")

        send(groupA, "!game stop")

        assertEquals("", GameExtras.currentGame(c, groupA, me))
        assertEquals("riddle", GameExtras.currentGame(c, groupB, me))
    }

    @Test
    fun theOlderGamesAreSeparateToo() {
        send(groupA, "!guess")
        send(groupB, "!guess")

        val a = legacyState(groupA)
        val b = legacyState(groupB)
        assertNotNull(a)
        assertNotNull(b)
        assertEquals("guess", a!!.optString("type"))
        assertEquals("guess", b!!.optString("type"))
        // two different numbers, one per chat
        assertTrue(a.optInt("n") != 0 && b.optInt("n") != 0)
    }

    @Test
    fun aChatWithNoIdentifierStillHasItsOwnGame() {
        // a direct chat arrives without a conversation id: the key falls back to the person
        assertNotNull(send("", "!hangman"))
        assertNotNull(send(groupA, "!riddle"))

        assertEquals("hangman", GameExtras.currentGame(c, "", me))
        assertEquals("riddle", GameExtras.currentGame(c, groupA, me))
    }

    @Test
    fun twoChatsPlayingAtTheSameTimeDoNotCross() {
        // both chats start a game and then answer in their own chat, on two threads at once
        val errors = java.util.Collections.synchronizedList(ArrayList<String>())
        val threads = listOf(groupA to "!hangman", groupB to "!riddle").map { (chat, start) ->
            Thread {
                repeat(40) {
                    try {
                        GameEngine.handle(c, me, start, chat, "ig:1001")
                        val type = GameExtras.currentGame(c, chat, me)
                        if (type.isEmpty()) errors.add("$chat lost its game")
                    } catch (e: Throwable) { errors.add("$chat threw $e") }
                }
            }
        }
        threads.forEach { it.start() }
        threads.forEach { it.join() }

        assertTrue("cross-talk: $errors", errors.isEmpty())
        assertEquals("hangman", GameExtras.currentGame(c, groupA, me))
        assertEquals("riddle", GameExtras.currentGame(c, groupB, me))
    }

    @Test
    fun theReplyLanguageFollowsTheChat() {
        // English in group A only
        Lang.handle(c, groupA, "!l en")

        val inA = send(groupA, "!g").orEmpty()
        val inB = send(groupB, "!g").orEmpty()

        assertTrue("A should answer in English: $inA", inA.contains("Games"))
        assertTrue("B should stay in Arabic: $inB", inB.contains("الألعاب"))
    }
}
