package studio.desk

import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.Timeout
import studio.sim.SimStudio
import studio.testkit.Fixtures
import java.io.IOException
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import java.nio.file.Files
import java.nio.file.attribute.PosixFilePermissions
import kotlin.streams.toList
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The desk holds private drafts and stands in a browser beside every other page. Here somebody else tries to get in. */
@Suppress("MagicNumber")
internal class DeskServerTest {
    @get:Rule val limit: Timeout = Timeout.seconds(60)

    private val run = assertNotNull(SimStudio(Fixtures.repoRoot()).desk("mini", 1))
    private val desk = DeskClient(run)
    private val host = "127.0.0.1:${desk.port}"
    private val word =
        desk.server.address
            .trimEnd('/')
            .substringAfterLast('/')

    @After
    fun close() = desk.close()

    @Test
    fun withoutTheWordNothingIsShownAndNothingIsPlayed() {
        val other = word.reversed().replace('0', '1')
        for (start in listOf("http://$host/", "http://$host/$other/", "http://$host/$word", "http://$host/x/$word/")) {
            for ((method, path) in listOf("GET" to "", "GET" to "state", "POST" to "answer/0")) {
                val reply = desk.send(method, path, start)
                assertEquals(403, reply.statusCode(), "$method $start$path")
                assertEquals("", reply.body())
            }
        }
        assertEquals(emptyList(), run.frame.journal)
        assertEquals(32, word.length)
        DeskClient(run).use { assertTrue(word !in it.server.address, "Each desk has a word of its own") }
    }

    /** A name of somebody else can be made to point to this computer. The browser then sends that name as the host. */
    @Test
    fun aForeignHostIsRefusedEvenWithTheWord() {
        assertEquals("200", status("Host: $host"))
        val foreign = listOf("Host: other.example:${desk.port}", "Host: 127.0.0.1", "Host: localhost:${desk.port}")
        for (name in foreign) assertEquals("403", status(name), name)
        assertEquals(
            "400",
            status("Host: $host\r\nHost: other.example"),
            "Two hosts at once are refused by the JDK itself",
        )
    }

    @Test
    fun noOtherPageMayReadAnAnswer() {
        val asked = arrayOf("Origin", "https://other.example", "Access-Control-Request-Method", "POST")
        for ((method, path) in listOf("GET" to "", "GET" to "state", "OPTIONS" to "answer/0", "GET" to "nothing")) {
            for (start in listOf(desk.server.address, "http://$host/")) {
                val headers = desk.send(method, path, start, *asked).headers()
                assertTrue(headers.map().keys.none { it.startsWith("access-control", ignoreCase = true) }, "$headers")
                assertEquals("same-origin", headers.firstValue("Cross-Origin-Resource-Policy").get())
            }
        }
    }

    @Test
    fun onlyThisComputerReachesTheDesk() {
        val outside =
            NetworkInterface
                .networkInterfaces()
                .flatMap {
                    it.inetAddresses()
                }.filter { !it.isLoopbackAddress }
        for (address in outside.toList()) {
            assertFailsWith<IOException>(
                "$address",
            ) { Socket().use { it.connect(InetSocketAddress(address, desk.port), 2_000) } }
        }
    }

    @Test
    fun thePageMayOnlyTalkToTheDeskAndOnlyPutsWordsInAsText() {
        val reply = desk.send("GET", "")
        val policy = reply.headers().firstValue("Content-Security-Policy").get()
        assertTrue(policy.startsWith("default-src 'none'; "), policy)
        assertTrue("connect-src 'self'" in policy && "unsafe" !in policy && "http" !in policy, policy)
        assertEquals("no-referrer", reply.headers().firstValue("Referrer-Policy").get())
        assertNull(
            Regex("innerHTML|outerHTML|insertAdjacent|document\\.write|https?:|\\{\\{|eval").find(reply.body())?.value,
        )
        val state = desk.send("GET", "state").headers()
        assertEquals("application/json; charset=utf-8", state.firstValue("Content-Type").get())
        assertEquals("nosniff", state.firstValue("X-Content-Type-Options").get())
    }

    @Test
    fun theFileThatLeadsToTheDeskIsForItsOwnerAlone() {
        val file = door(desk.server.address)
        assertTrue(desk.server.address in Files.readString(file) && word !in "$file")
        if ("posix" in file.fileSystem.supportedFileAttributeViews()) {
            assertEquals("rw-------", PosixFilePermissions.toString(Files.getPosixFilePermissions(file)))
        }
        Files.delete(file)
    }

    @Test
    fun aHandThatDoesNotExistIsUnknown() {
        val unknown =
            listOf(
                "GET" to "answer/0",
                "POST" to "state",
                "POST" to "answer/one",
                "POST" to "leave",
                "GET" to "nothing",
            )
        for ((method, path) in unknown) assertEquals(404, desk.send(method, path).statusCode(), "$method $path")
        assertEquals(emptyList(), run.frame.journal)
    }

    /** By hand, because the HTTP client of the JDK does not let anybody lie about the host. */
    private fun status(host: String): String =
        Socket("127.0.0.1", desk.port).use { socket ->
            socket.soTimeout = 20_000
            socket.getOutputStream().write(
                "GET /$word/state HTTP/1.1\r\n$host\r\nConnection: close\r\n\r\n".toByteArray(),
            )
            socket
                .getInputStream()
                .bufferedReader()
                .readLine()
                .split(' ')[1]
        }
}
