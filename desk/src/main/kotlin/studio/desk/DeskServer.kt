package studio.desk

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.serialization.json.Json
import java.net.InetAddress
import java.net.InetSocketAddress
import java.security.SecureRandom
import java.util.HexFormat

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
        "default-src 'none'; script-src 'nonce-$pass'; style-src 'nonce-$pass'; connect-src 'self'; img-src data:; " +
            "base-uri 'none'; form-action 'none'; frame-ancestors 'none'"
    private val page =
        checkNotNull(javaClass.getResource("/studio/desk.html"))
            .readText()
            .replace("{{colors}}", colors.css)
            .replace("{{pass}}", pass)
    private val server =
        HttpServer.create(InetSocketAddress(InetAddress.getByName(HERE), FREE_PORT), USUAL).also {
            it.createContext("/") { call -> call.use(::serve) }
        }
    private val host = "$HERE:${server.address.port}"

    val address: String = "http://$host/$word/"

    init {
        server.start()
    }

    override fun close() {
        server.stop(AT_ONCE)
        robot.close()
    }

    private fun serve(exchange: HttpExchange) {
        val path = exchange.requestURI.path.orEmpty()
        val known = exchange.requestHeaders["Host"] == listOf(host) && path.startsWith("/$word/")
        val asked = "${exchange.requestMethod} ${path.removePrefix("/$word/")}"
        val reply = if (known) reply(asked) else Reply(FORBIDDEN)
        val body = reply.body.toByteArray()
        exchange.responseHeaders.apply {
            set("Content-Type", "${reply.type}; charset=utf-8")
            set("Content-Security-Policy", policy)
            for ((name, value) in GUARDS) set(name, value)
        }
        exchange.sendResponseHeaders(reply.status, if (body.isEmpty()) NOTHING else body.size.toLong())
        if (body.isNotEmpty()) exchange.responseBody.write(body)
    }

    private fun reply(asked: String): Reply =
        when {
            asked == "GET " -> Reply(FINE, page, "text/html")
            asked == "GET state" || hand(asked) -> Reply(FINE, Json.encodeToString(robot.view), "application/json")
            else -> Reply(UNKNOWN)
        }

    /** Gives a hand to the robot, such as `POST go/12`. False when there is none of that name. */
    private fun hand(asked: String): Boolean {
        val number = asked.substringAfter('/', "0").toIntOrNull() ?: return false
        when (asked.substringBefore('/')) {
            "POST go" -> robot.hand("Looking for a road to line ${number.inc()} …") { go(number) }
            "POST answer" -> robot.hand { answer(number) }
            "POST flag" -> robot.hand { flip(number) }
            "POST back" -> robot.hand { back() }
            "POST forth" -> robot.hand { forth() }
            else -> return false
        }
        return true
    }

    private class Reply(
        val status: Int,
        val body: String = "",
        val type: String = "text/plain",
    )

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
        const val UNKNOWN = 404
        const val NOTHING = -1L
        val GUARDS =
            mapOf(
                "Cache-Control" to "no-store",
                "Cross-Origin-Resource-Policy" to "same-origin",
                "Referrer-Policy" to "no-referrer",
                "X-Content-Type-Options" to "nosniff",
            )

        fun random(): String = HexFormat.of().formatHex(ByteArray(BYTES).also(SecureRandom()::nextBytes))
    }
}
