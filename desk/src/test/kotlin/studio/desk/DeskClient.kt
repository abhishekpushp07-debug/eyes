package studio.desk

import kotlinx.serialization.json.Json
import studio.sim.DeskRun
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.net.http.HttpResponse.BodyHandlers
import java.time.Duration
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What the page does, without a page: one hand, then the state again and again until the robot is done, within 20 seconds. */
@Suppress("MagicNumber")
internal class DeskClient(
    run: DeskRun,
) : AutoCloseable {
    val robot = DeskRobot(DeskPlay(run, "desk"))
    val server = DeskServer(robot, DeskColors(run.phone, dark = true))
    val port: Int = URI(server.address).port
    private val client =
        HttpClient
            .newBuilder()
            .proxy(HttpClient.Builder.NO_PROXY)
            .connectTimeout(LIMIT)
            .build()

    fun send(
        method: String,
        path: String,
        address: String = server.address,
        vararg headers: String,
    ): HttpResponse<String> {
        val request = HttpRequest.newBuilder(URI(address + path)).timeout(LIMIT)
        if (headers.isNotEmpty()) request.headers(*headers)
        return client.send(request.method(method, HttpRequest.BodyPublishers.noBody()).build(), BodyHandlers.ofString())
    }

    fun state(): DeskView = view(send("GET", "state"))

    /** The first word after a hand, while the robot may still be at work. */
    fun press(hand: String): DeskView = view(send("POST", hand))

    fun hand(hand: String): DeskView {
        press(hand)
        return settled().also { assertFalse(DeskRobot.FAULT in it.message, it.message) }
    }

    fun settled(): DeskView {
        val end = System.nanoTime() + LIMIT.toNanos()
        while (true) {
            val view = state()
            if (!view.busy) return view
            assertTrue(System.nanoTime() < end, "The robot is still busy: ${view.message}")
            Thread.sleep(5)
        }
    }

    override fun close() = server.close()

    private fun view(reply: HttpResponse<String>): DeskView {
        assertEquals(200, reply.statusCode())
        return Json.decodeFromString(reply.body())
    }

    private companion object {
        val LIMIT: Duration = Duration.ofSeconds(20)
    }
}
