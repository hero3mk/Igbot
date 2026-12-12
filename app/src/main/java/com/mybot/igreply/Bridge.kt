package com.mybot.igreply

import android.content.Context
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.security.SecureRandom

/**
 * A tiny HTTP server on 127.0.0.1 that only this phone can reach.
 *
 * The Termux script logs into the bot account with the unofficial API, reads the conversations
 * (including the busy groups where Instagram never sends the text) and posts each new message
 * here. Replix answers with its own games, rules and AI, and the script sends that back.
 *
 * Guarded by a token so no other app on the phone can drive the bot.
 */
object Bridge {

    const val PORT = 8765
    private const val ASSET = "bridge.py"

    private val pool = java.util.concurrent.Executors.newCachedThreadPool()
    @Volatile private var server: ServerSocket? = null
    @Volatile private var lastError: String = ""
    @Volatile var lastAt: Long = 0L
    @Volatile var handled: Int = 0

    fun running(): Boolean = server != null

    /** How often the Termux script checks the conversations. He changes it in the bridge card. */
    fun poll(c: Context): Int = Store.getI(c, "bridgePoll", 30).coerceIn(3, 600)

    /**
     * Minutes between the light safety checks while the live connection is on.
     * Ten by default: the live connection is the primary path, this only catches what it missed.
     */
    fun safetyMinutes(c: Context): Int = Store.getI(c, "bridgeSafety", 10).coerceIn(1, 60)
    fun error(): String = lastError

    fun token(c: Context): String {
        var t = Sec.read(c, "bridgeToken", "")
        if (t.length < 12) {
            t = newToken()
            Sec.write(c, "bridgeToken", t)
        }
        return t
    }

    private fun newToken(): String {
        val r = SecureRandom()
        val sb = StringBuilder()
        val chars = "abcdefghijkmnpqrstuvwxyz23456789"
        repeat(24) { sb.append(chars[r.nextInt(chars.length)]) }
        return sb.toString()
    }

    /** The exact lines he pastes into Termux, with the token already filled in. */
    fun commands(c: Context): String {
        val t = token(c)
        return "curl -s \"http://127.0.0.1:$PORT/$ASSET?t=$t\" -o ~/bridge.py\n" +
            "# only if it says the version is old: python -m pip install -U instagrapi\n" +
            "termux-wake-lock && python ~/bridge.py"
    }

    fun urlForScript(c: Context): String = "http://127.0.0.1:$PORT/$ASSET?t=" + token(c)

    @Synchronized
    fun start(c: Context) {
        if (server != null) return
        val app = c.applicationContext
        try {
            val ss = ServerSocket(PORT, 8, InetAddress.getByName("127.0.0.1"))
            server = ss
            val th = Thread {
                while (!ss.isClosed) {
                    val s = try { ss.accept() } catch (t: Throwable) { break }
                    Thread { serve(app, s) }.also { it.isDaemon = true }.start()
                }
            }
            th.isDaemon = true
            th.start()
            lastError = ""
            Store.setS(app, "bridgeStartedAt", System.currentTimeMillis().toString())
        } catch (t: Throwable) {
            Crash.note(app, "bridge", t)
            lastError = t.message ?: t.javaClass.simpleName
            server = null
        }
    }

    @Synchronized
    fun stop() {
        try { server?.close() } catch (t: Throwable) { }
        server = null
    }

    // ---------- one request ----------

    private fun serve(app: Context, s: Socket) {
        try {
            s.soTimeout = 10000
            val input = BufferedInputStream(s.getInputStream())
            val head = StringBuilder()
            while (!head.endsWith("\r\n\r\n") && head.length < 8192) {
                val b = input.read()
                if (b < 0) break
                head.append(b.toChar())
            }
            val lines = head.toString().split("\r\n")
            if (lines.isEmpty()) { s.close(); return }
            val first = lines[0].split(" ")
            val method = first.getOrNull(0).orEmpty()
            val target = first.getOrNull(1).orEmpty()
            var length = 0
            var token = ""
            for (l in lines.drop(1)) {
                val i = l.indexOf(':')
                if (i <= 0) continue
                val k = l.substring(0, i).trim().lowercase()
                val v = l.substring(i + 1).trim()
                if (k == "content-length") length = v.toIntOrNull() ?: 0
                if (k == "x-replix-token") token = v
            }
            val query = if (target.contains("?")) target.substringAfter("?") else ""
            val path = target.substringBefore("?")
            val qToken = query.split("&").firstOrNull { it.startsWith("t=") }?.substring(2).orEmpty()
            val good = token == token(app) || qToken == token(app)

            if (path == "/$ASSET" && method == "GET" && good) {
                respond(s, 200, "text/x-python; charset=utf-8", script(app).toByteArray(Charsets.UTF_8))
                return
            }
            if (!good) {
                respond(s, 403, "application/json", "{\"error\":\"token\"}".toByteArray(Charsets.UTF_8))
                return
            }
            if (path == "/config") {
                val out = JSONObject()
                    .put("poll", poll(app))
                    .put("safety", safetyMinutes(app))
                    .put("realtime", Store.getB(app, "bridgeRealtime", true))
                    .toString()
                respond(s, 200, "application/json", out.toByteArray(Charsets.UTF_8))
                return
            }
            if (path == "/ping") {
                respond(s, 200, "application/json", "{\"ok\":true}".toByteArray(Charsets.UTF_8))
                return
            }
            if (path == "/stats" && method == "POST") {
                // the script measured what it moved today; the card shows this number
                val body = readBody(input, length)
                val json = try { JSONObject(body) } catch (t: Throwable) { JSONObject() }
                Store.noteStats(app, json.optString("day", ""), json.optLong("rx", 0L), json.optLong("tx", 0L))
                respond(s, 200, "application/json", "{\"ok\":true}".toByteArray(Charsets.UTF_8))
                return
            }
            if (path == "/msg" && method == "POST") {
                val body = readBody(input, length)
                lastAt = System.currentTimeMillis()
                val json = try { JSONObject(body) } catch (t: Throwable) { JSONObject() }
                val sender = json.optString("sender", "Instagram")
                val text = json.optString("text", "")
                val conv = json.optString("conv", sender)
                val isGroup = json.optBoolean("group", true)
                // the script knows the real Instagram user id of the sender; the notification path does not
                val sid = json.optString("sender_id", "").trim()
                if (text.isBlank()) {
                    respond(s, 200, "application/json", "{\"reply\":null}".toByteArray(Charsets.UTF_8))
                    return
                }
                val who = sender.ifBlank { "Instagram" }
                Users.noteName(app, Users.key(app, who), who)
                // never let a slow answer hang the script: it gives up after 25s, so answer inside 12
                val reply = try {
                    val job = pool.submit(java.util.concurrent.Callable { Pipe.answer(app, who, text, conv, isGroup, sid) })
                    try {
                        job.get(12, java.util.concurrent.TimeUnit.SECONDS)
                    } catch (t: Throwable) {
                        job.cancel(true)
                        Store.addLog(app, LogEntry(System.currentTimeMillis(), 0L, who, text, "", "Bridge", false, "BRIDGE_SLOW"))
                        null
                    }
                } catch (t: Throwable) {
                    Crash.note(app, "bridge", t); null
                }
                if (!reply.isNullOrBlank()) {
                    handled++
                    Store.addLog(app, LogEntry(lastAt, 0L, who, text, reply, "Bridge", false, "BRIDGE"))
                } else {
                    Store.addLog(app, LogEntry(lastAt, 0L, who, text, "", "Bridge", false, "BRIDGE_NONE"))
                }
                val out = JSONObject().put("reply", reply ?: JSONObject.NULL).toString()
                respond(s, 200, "application/json", out.toByteArray(Charsets.UTF_8))
                return
            }
            respond(s, 404, "application/json", "{\"error\":\"not found\"}".toByteArray(Charsets.UTF_8))
        } catch (t: Throwable) {
            Crash.note(app, "bridge", t)
            lastError = t.message ?: t.javaClass.simpleName
        } finally {
            try { s.close() } catch (t: Throwable) { }
        }
    }

    private fun readBody(input: InputStream, length: Int): String {
        if (length <= 0) return ""
        val buf = ByteArray(length.coerceAtMost(1_000_000))
        var read = 0
        while (read < buf.size) {
            val n = input.read(buf, read, buf.size - read)
            if (n < 0) break
            read += n
        }
        return String(buf, 0, read, Charsets.UTF_8)
    }

    private fun respond(s: Socket, code: Int, type: String, body: ByteArray) {
        val out: OutputStream = s.getOutputStream()
        val reason = when (code) { 200 -> "OK"; 403 -> "Forbidden"; 404 -> "Not Found"; else -> "Error" }
        val head = "HTTP/1.1 $code $reason\r\nContent-Type: $type\r\nContent-Length: ${body.size}\r\nConnection: close\r\n\r\n"
        out.write(head.toByteArray(Charsets.UTF_8))
        out.write(body)
        out.flush()
    }

    private fun script(c: Context): String {
        val raw = try {
            c.assets.open(ASSET).bufferedReader(Charsets.UTF_8).use { it.readText() }
        } catch (t: Throwable) {
            Crash.note(c, "bridge", t)
            return "# bridge.py is missing from the app\n"
        }
        return raw.replace("__PORT__", PORT.toString())
            .replace("__TOKEN__", token(c))
            .replace("__POLL__", poll(c).toString())
    }
}
