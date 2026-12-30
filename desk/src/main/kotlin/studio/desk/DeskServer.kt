package studio.desk

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.serialization.json.Json
import java.io.IOException
import java.io.InputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.security.SecureRandom
import java.util.HexFormat
import java.util.concurrent.Executors

/**
 * Serves the desk to the browser of this computer and to nobody else. It shows drafts that nobody has read yet, and every
 * page open in that browser can knock at a port of this computer. So each request must carry the random word that only
 * [address] holds, and must ask for our own host: a foreign name that points to 127.0.0.1 is still a foreign page.
 */
internal class DeskServer(
    private val robot: DeskRobot,
    colors: DeskColors,
) : AutoCloseable {
    private val word = random()
    private val pass = random()

    /** The page may run its own script, wear its own style and talk to this server. Everything else is closed to it. */
    private val policy =
        "default-src 'none'; script-src 'nonce-$pass'; style-src 'nonce-$pass'; connect-src 'self'; " +
            "img-src 'self' data:; media-src blob:; base-uri 'none'; form-action 'none'; frame-ancestors 'none'"
    private val page =
        resource("desk.html")
            .replace("{{colors}}", colors.css)
            .replace("{{pass}}", pass)
            .replace("{{point}}", resource("point.js"))

    /** A thread for each call, so that a program that sends half a call and waits holds up nobody but itself. */
    private val callers = Executors.newCachedThreadPool()
    private val server =
        HttpServer.create(InetSocketAddress(InetAddress.getByName(HERE), FREE_PORT), USUAL).also {
            it.createContext("/") { call -> call.use(::serve) }
            it.executor = callers
        }
    private val host = "$HERE:${server.address.port}"

    val address: String = "http://$host/$word/"

    init {
        server.start()
    }

    override fun close() {
        server.stop(AT_ONCE)
        callers.shutdownNow()
        robot.close()
    }

    private fun serve(exchange: HttpExchange) {
        val path = exchange.requestURI.path.orEmpty()
        val known = exchange.requestHeaders["Host"] == listOf(host) && path.startsWith("/$word/")
        val asked = "${exchange.requestMethod} ${path.removePrefix("/$word/")}"
        val seen =
            exchange.requestURI.query
                ?.removePrefix("turn=")
                ?.toIntOrNull()
        val reply = if (known) reply(asked, seen, exchange.requestBody) else Reply(FORBIDDEN)
        val body = reply.body
        exchange.responseHeaders.apply {
            set("Content-Type", reply.type)
            set("Content-Security-Policy", policy)
            for ((name, value) in GUARDS) set(name, value)
        }
        exchange.sendResponseHeaders(reply.status, if (body.isEmpty()) NOTHING else body.size.toLong())
        if (body.isNotEmpty()) exchange.responseBody.write(body)
    }

    private fun reply(
        asked: String,
        seen: Int?,
        body: InputStream,
    ): Reply =
        when {
            asked == "GET " -> Reply("text/html", page)
            asked.startsWith(MEDIA) -> medium(asked.removePrefix(MEDIA))
            asked == "POST point" -> if (point(body)) state() else Reply(WRONG)
            asked == "GET state" || hand(asked) || hand(asked, seen ?: NEVER) -> state()
            else -> Reply(UNKNOWN)
        }

    private fun state() = Reply("application/json", Json.encodeToString(robot.view))

    /** A picture or a clip of the title by its name. A name that is not among them leads nowhere, whatever it looks like. */
    private fun medium(name: String): Reply {
        val medium = robot.media[name] ?: return Reply(UNKNOWN)
        return try {
            Reply(FINE, Files.newInputStream(medium.path, NOFOLLOW_LINKS).use(InputStream::readAllBytes), medium.type)
        } catch (_: IOException) {
            Reply(UNKNOWN)
        }
    }

    /** False when this is not what the page sends. */
    private fun point(body: InputStream): Boolean {
        val touch =
            try {
                Json.decodeFromString<Touch>(body.readNBytes(LONGEST).decodeToString())
            } catch (_: IllegalArgumentException) {
                return false
            }
        robot.hand { point(touch) }
        return true
    }

    /** Gives a hand to the robot, such as `POST go/12`. False when there is none of that name. */
    private fun hand(asked: String): Boolean {
        val number = number(asked) ?: return false
        when (asked.substringBefore('/')) {
            "POST go" -> robot.hand("Looking for a road to line ${number.inc()} …") { go(number) }
            "POST back" -> robot.hand { back() }
            "POST forth" -> robot.hand { forth() }
            "POST drop" -> robot.hand { drop() }
            else -> return false
        }
        return true
    }

    /** The hands that mean what the page showed when they were raised: this answer, this flag, this draft. */
    private fun hand(
        asked: String,
        seen: Int,
    ): Boolean {
        val number = number(asked) ?: return false
        when (asked.substringBefore('/')) {
            "POST answer" -> robot.hand(seen = seen) { answer(number) }
            "POST flag" -> robot.hand(seen = seen) { flip(number) }
            "POST write" -> robot.hand("Writing and compiling …", seen) { write() }
            "POST undo" -> robot.hand("Taking it back …", seen) { undo() }
            else -> return false
        }
        return true
    }

    private fun number(asked: String): Int? = asked.substringAfter('/', "0").toIntOrNull()

    private class Reply(
        val status: Int,
        val body: ByteArray = byteArrayOf(),
        val type: String = "text/plain",
    ) {
        constructor(type: String, words: String) : this(FINE, words.toByteArray(), "$type; charset=utf-8")
    }

    private companion object {
        init {
            // Without this the head and the body of an answer wait for each other, and every key takes 40 ms longer.
            System.setProperty("sun.net.httpserver.nodelay", "true")
        }

        const val HERE = "127.0.0.1"
        const val FREE_PORT = 0
        const val USUAL = 0
        const val AT_ONCE = 0
        const val BYTES = 16
        const val FINE = 200
        const val FORBIDDEN = 403
        const val WRONG = 400
        const val UNKNOWN = 404
        const val MEDIA = "GET media/"

        /** The bytes of an outline that a hand drew for a whole minute. */
        const val LONGEST = 262_144
        const val NOTHING = -1L

        /** The turn of a hand that does not say what it saw. */
        const val NEVER = -1
        val GUARDS =
            mapOf(
                "Cache-Control" to "no-store",
                "Cross-Origin-Resource-Policy" to "same-origin",
                "Referrer-Policy" to "no-referrer",
                "X-Content-Type-Options" to "nosniff",
            )

        fun resource(name: String): String =
            checkNotNull(DeskServer::class.java.getResource("/studio/$name")).readText()

        fun random(): String = HexFormat.of().formatHex(ByteArray(BYTES).also(SecureRandom()::nextBytes))
    }
}
