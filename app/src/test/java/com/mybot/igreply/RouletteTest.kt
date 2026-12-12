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
 * The rule that only the player whose turn it is can eliminate somebody, checked through the same
 * doors a real message comes in by: the notification path (GameEngine.handle) and the bridge and
 * screen reader path (Pipe.answer).
 *
 * The point of these tests is that the app decides who is asking, not the message. A message that
 * names a player, mentions them, or claims to be somebody, from a sender whose turn it is not, must
 * leave the round exactly as it was.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
class RouletteTest {

    private lateinit var c: Context
    private val conv = "test group"
    private val players = listOf("Ali", "Sara", "Omar")

    @Before
    fun setUp() {
        c = ApplicationProvider.getApplicationContext()
        Store.setB(c, "enabled", true)
        Store.setB(c, "gamesOn", true)
        Loc.pick(c, "en")
    }

    /** One message in, one reply out, exactly the way the notification listener does it. */
    private fun send(who: String, text: String): String? = GameEngine.handle(c, who, text, conv)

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
    fun aDifferentPlayerCannotEliminate() {
        val turn = startRound()
        val others = Roulette.stillIn(c, conv).filter { it != turn }
        val victim = others.first()
        val intruder = others.last()
        val before = Roulette.stillIn(c, conv)

        // the wrong sender names a live player, in every shape the command takes
        assertNotNull(send(intruder, "!roulette $victim"))
        assertEquals(before, Roulette.stillIn(c, conv))
        assertEquals(turn, Roulette.turn(c, conv))

        send(intruder, "!ro $victim")
        assertEquals(before, Roulette.stillIn(c, conv))

        send(intruder, victim)
        assertEquals(before, Roulette.stillIn(c, conv))

        // and through the bridge and screen reader door, which is the same engine
        assertNotNull(Pipe.answer(c, intruder, "!roulette $victim", conv, true))
        assertEquals(before, Roulette.stillIn(c, conv))
        assertEquals(turn, Roulette.turn(c, conv))
    }

    @Test
    fun thePlayerWhoseTurnItIsEliminates() {
        val turn = startRound()
        val victim = Roulette.stillIn(c, conv).first { it != turn }
        val before = Roulette.stillIn(c, conv).size

        assertNotNull(send(turn, "!roulette $victim"))

        assertEquals(before - 1, Roulette.stillIn(c, conv).size)
        assertTrue(victim !in Roulette.stillIn(c, conv))
        // the one who went out is the one who picks next
        assertEquals(victim, Roulette.turn(c, conv))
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
