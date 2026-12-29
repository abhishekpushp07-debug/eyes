package studio.app.dev

import Moment
import Shot
import StoryboardTask
import StoryboardView
import java.awt.image.BufferedImage
import java.nio.file.Files
import java.util.Base64
import javax.imageio.ImageIO
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class StoryboardTest {
    private val root = Files.createTempDirectory("board").toRealPath()
    private val build = root.resolve("build")
    private val page = build.resolve("storyboard.html")
    private val view = StoryboardView("en", "compact", "dark")
    private val lines = (1..7).map { if (it == 4) "<script>&" else "row $it" }

    @AfterTest fun removeTemporaryPage() {
        Files.walk(root).use { paths -> paths.sorted(Comparator.reverseOrder()).forEach(Files::delete) }
    }

    private fun shot(kind: Moment, line: Int) = Shot(kind, "key$line", line) {
        BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB).apply { setRGB(0, 0, line) }
    }

    private val open = shot(Moment.OPEN, 1)
    private val end = shot(Moment.END, 7)

    @Test fun firstAppearancesKeepRouteOrderAtExistingLines() {
        val question = shot(Moment.QUESTION, 4)
        val scene = shot(Moment.SCENE, 2)
        val pin = shot(Moment.PIN, 5)
        val order = listOf(open, scene, pin, question, shot(Moment.TIMED, 3), shot(Moment.QUESTION, 6), end)
        StoryboardTask.write(root, page, lines, view) { requested ->
            assertEquals(view, requested)
            sequence {
                for (s in order) {
                    yield(s)
                    yield(s.copy(capture = { error("redrawn") }))
                    if (s == question) yield(pin.copy(capture = { error("already seen") }))
                }
            }
        }
        val html = Files.readString(page)
        assertFalse("<script>" in html)
        val rows = Regex("<figcaption>(.*?)</figcaption>").findAll(html).map { it.groupValues[1] }.toList()
        assertEquals(order.map {
            val label = if (it.line == 4) "&lt;script&gt;&amp;" else lines[it.line - 1]
            "${it.line} · <code dir=auto>$label</code>"
        }, rows)
        val images = Regex("""src="data:image/png;base64,([^"]+)"""").findAll(html)
        assertEquals(order.map { it.line }, images.map {
            ImageIO.read(Base64.getDecoder().decode(it.groupValues[1]).inputStream()).getRGB(0, 0) and 255
        }.toList())
    }

    @Test fun explicitRouteAndProfileReachTheReplay() {
        val route = Files.writeString(root.resolve("route"), "3")
        val selected = StoryboardView("fr", "wide", "light", route)
        StoryboardTask.write(root, page, lines, selected) {
            assertEquals(selected, it)
            sequenceOf(open, shot(Moment.PIN, Files.readString(requireNotNull(it.route)).toInt()), end)
        }
        assertTrue("PIN 3" in Files.readString(page))
    }

    @Test fun rejectMissingOrInconsistentReferencesAndPartialRoutes() {
        val pin = shot(Moment.PIN, 2)
        for (bad in listOf(
            listOf(open), listOf(end), listOf(open, pin, open, end), listOf(open, end, pin),
            listOf(open, pin.copy(line = 8), end), listOf(open, pin, pin.copy(line = 3), end),
        )) {
            assertFailsWith<IllegalArgumentException> {
                StoryboardTask.write(root, page, lines, view) { bad.asSequence() }
            }
            assertFalse(Files.exists(page))
        }
    }

    @Test fun failedCapturePreservesPreviousPageAndRemovesTemporaryOutput() {
        Files.createDirectory(build)
        Files.writeString(page, "old")
        assertFailsWith<IllegalStateException> {
            StoryboardTask.write(root, page, lines, view) {
                sequenceOf(open, end.copy(capture = { error("no image") }))
            }
        }
        assertEquals("old", Files.readString(page))
        assertEquals(listOf(page), Files.list(build).use { it.toList() })
    }

    @Test fun rejectDocsTitleAndTraversalBeforeReplay() {
        for (path in listOf("docs/out.html", "titles/sample/out.html", "build/../docs/out.html")) {
            assertFailsWith<IllegalArgumentException> {
                StoryboardTask.write(root, root.resolve(path), lines, view) { error("replayed") }
            }
        }
        assertFalse(Files.exists(build))
    }

    @Test fun rejectLinkedBuildFolderAndLinkedOutput() {
        val target = Files.createDirectory(root.resolve("docs"))
        val file = Files.writeString(target.resolve("out"), "safe")
        Files.createSymbolicLink(build, target)
        assertFailsWith<IllegalArgumentException> {
            StoryboardTask.write(root, page, lines, view) { error("replayed") }
        }
        Files.delete(build)
        Files.createDirectory(build)
        Files.createSymbolicLink(page, file)
        assertFailsWith<IllegalArgumentException> {
            StoryboardTask.write(root, page, lines, view) { error("replayed") }
        }
        assertEquals("safe", Files.readString(file))
    }
}
