package com.mybot.igreply

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * The two rules the game rests on, checked through the same doors a real message comes in by:
 * the notification path (GameEngine.handle) and the bridge and screen reader path (Pipe.answer).
 *
 * One: only the player whose turn it is can eliminate somebody, decided by the sender id the app
 * was given, never by what the message says. A sender with no id, an id that is not in the game,
 * or an id that is not the one holding the turn leaves the round exactly as it was.
 *
 * Two: after an elimination the bot picks a remaining player at random, and the player who went out
 * never gets the next turn.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
class RouletteTest {

    private lateinit var c: Context
    private val conv = "test group"
    private val players = listOf("Ali", "Sara", "Omar")
    private val ids = mapOf("Ali" to "ig:1001", "Sara" to "ig:1002", "Omar" to "ig:1003")

    @Before
    fun setUp() {
        c = ApplicationProvider.getApplicationContext()
        Store.setB(c, "enabled", true)
        Store.setB(c, "gamesOn", true)
        Loc.pick(c, "en")
    }

    /** One message in, one reply out, exactly the way the notification listener does it. */
    private fun send(who: String, sid: String, text: String): String? = GameEngine.handle(c, who, text, conv, sid)

    private fun send(who: String, text: String): String? = send(who, ids.getValue(who), text)

    /** Three players joined and the round is running; returns whoever the roulette picked. */
    private fun startRound(): String {
        players.forEach { assertNotNull(send(it, "!roulette")) }
        assertEquals("lobby", Roulette.phase(c, conv))
        assertEquals(3, Roulette.stillIn(c, conv).size)
        assertNotNull(send("Ali", "!roulette start"))
        assertEquals("play", Roulette.phase(c, conv))
        val turn = Roulette.turn(c, conv)
        assertNotNull(turn)
        assertTrue(turn!! in Roulette.stillIn(c, conv))
        return turn
    }

    @Test
    fun withoutASenderIdTheGameDoesNotStart() {
        // the notification listener has no sender id, so the lobby never opens
        assertNotNull(send("Ali", "", "!roulette"))
        assertEquals("", Roulette.phase(c, conv))
        assertEquals(0, Roulette.stillIn(c, conv).size)
    }

    @Test
    fun aDifferentPlayerCannotEliminate() {
        val turn = startRound()
        val others = Roulette.stillIn(c, conv).filter { it != turn }
        val victim = others.first()
        val intruder = others.last()
        val before = Roulette.stillIn(c, conv)

        assertNotNull(send(intruder, "!roulette $victim"))
        assertEquals(before, Roulette.stillIn(c, conv))
        assertEquals(turn, Roulette.turn(c, conv))

        send(intruder, "!ro $victim")
        assertEquals(before, Roulette.stillIn(c, conv))

        send(intruder, victim)
        assertEquals(before, Roulette.stillIn(c, conv))

        // the bridge and screen reader door is the same engine and the same rule
        assertNotNull(Pipe.answer(c, intruder, "!roulette $victim", conv, true, ids.getValue(intruder)))
        assertEquals(before, Roulette.stillIn(c, conv))
        assertEquals(turn, Roulette.turn(c, conv))
    }

    @Test
    fun anUnknownSenderIdChangesNothing() {
        val turn = startRound()
        val victim = Roulette.stillIn(c, conv).first { it != turn }
        val before = Roulette.stillIn(c, conv)

        // a sender the game has never seen, with an id of its own
        assertNotNull(send("Zed", "ig:9999", "!roulette $victim"))
        assertEquals(before, Roulette.stillIn(c, conv))
        assertEquals(turn, Roulette.turn(c, conv))

        // and the same message with no id at all
        send("Zed", "", "!roulette $victim")
        assertEquals(before, Roulette.stillIn(c, conv))
    }

    @Test
    fun thePlayerWhoseTurnItIsEliminatesAndTheBotPicksTheNext() {
        val turn = startRound()
        val victim = Roulette.stillIn(c, conv).first { it != turn }
        val before = Roulette.stillIn(c, conv).size

        assertNotNull(send(turn, "!roulette $victim"))

        assertEquals(before - 1, Roulette.stillIn(c, conv).size)
        assertTrue(victim !in Roulette.stillIn(c, conv))
        // the one who went out never picks next: the bot picks a remaining player
        val next = Roulette.turn(c, conv)
        assertNotNull(next)
        assertTrue(next!! != victim)
        assertTrue(next in Roulette.stillIn(c, conv))
    }

    @Test
    fun aClaimInsideTheMessageMovesNothing() {
        val turn = startRound()
        val intruder = Roulette.stillIn(c, conv).first { it != turn }
        val before = Roulette.stillIn(c, conv)

        send(intruder, turn)                 // just the name of the player whose turn it is
        send(intruder, "@$turn pick")
        send(intruder, "I am $turn")
        send(intruder, "أنا $turn")

        assertEquals(before, Roulette.stillIn(c, conv))
        assertEquals(turn, Roulette.turn(c, conv))
    }

    @Test
    fun onlyThePlayerWhoOpenedCanStop() {
        val turn = startRound()
        // somebody who did not open the game and is not holding the turn either
        val other = Roulette.stillIn(c, conv).first { it != turn && it != "Ali" }

        assertNotNull(send(other, "!roulette stop"))
        assertEquals("play", Roulette.phase(c, conv))

        send("Ali", "!roulette stop")
        assertEquals("", Roulette.phase(c, conv))
        assertEquals(0, players.sumOf { GameEngine.score(c, it) })
    }

    @Test
    fun thePodiumGetsThePoints() {
        startRound()
        var guard = 0
        while (Roulette.phase(c, conv) == "play" && guard++ < 10) {
            val holder = Roulette.turn(c, conv) ?: break
            val victim = Roulette.stillIn(c, conv).firstOrNull { it != holder } ?: break
            send(holder, "!roulette $victim")
        }

        assertEquals("", Roulette.phase(c, conv))
        val scores = players.associateWith { GameEngine.score(c, it) }
        assertEquals(16, scores.values.sum())        // 8 + 5 + 3
        assertTrue(scores.values.contains(8))
        assertTrue(scores.values.contains(5))
        assertTrue(scores.values.contains(3))
    }
}
