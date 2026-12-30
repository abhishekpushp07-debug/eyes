package studio.app.walk

import org.junit.Test
import studio.sim.walk.Reader
import studio.sim.walk.WalkPlan
import studio.testkit.Fixtures
import java.io.File
import kotlin.math.roundToInt
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** P66.14: the page is what somebody reads who was not there, so it says what the walk did and nothing of the story. */
@Suppress("MagicNumber") // Nothing, one, and the only group of a pattern.
internal class WalkPageTest : WalkCase() {
    private val home = File("$PICTURES/WalkPageTest").also { it.deleteRecursively() }

    @Test fun `its numbers are those of the walk, and the words of the story are only in its pictures`() {
        val shown = mutableSetOf<String>()
        lateinit var facts: WalkFacts
        val page =
            walked { stage, camera ->
                val plans = stage.season()
                val listener =
                    object : AtStop {
                        override fun stop(
                            plan: WalkPlan,
                            answer: Int,
                        ) {
                            stage.glass.shown.flatMapTo(shown) { it.words }
                        }
                    }
                facts = WalkFacts(camera, plans) { stage.player.state }
                stage.play(plans, atStop = listOf(facts, listener))
                facts
            }
        val answers = facts.evenings.sumOf { it.plan.beats.size }
        assertContains(page, "1 of 1 walks ended · $answers of $answers stops seen · 0 open")
        val pictures = Regex("src=\"([^\"]+)\"").findAll(page).map { it.groupValues[1] }.toList()
        assertEquals(answers, pictures.size)
        assertEquals(emptyList(), pictures.filterNot { File(home, it).length() > 0 }, "Named and not there")
        facts.evenings.forEach { it.standsOn(page) }
        assertEquals(emptyList(), shown.filter { ' ' in it.trim() && it.trim() in page }, "Words of the story")
        assertEquals(emptyList(), listOf("http", "<script", "url(", "{{").filter { it in page }, "It needs no network")
        facts.found = listOf("e1-2: a target of 40 < 48 dp")
        val marked = WalkPage("mini", listOf(facts), home).html(Fixtures.read(WalkPage.SHEET))
        assertContains(marked, "1 open")
        assertContains(marked, "<li><a href=\"#$ROAD-e1-2\">e1-2</a>: a target of 40 &lt; 48 dp")
        assertContains(marked, "<figure id=\"$ROAD-e1-2\" class=\"bad\">")
    }

    @Test fun `a walk that stopped says so first and shows the glass`() {
        val page =
            walked { stage, camera ->
                val plans = stage.season().take(1)
                WalkFacts(camera, plans) { stage.player.state }.also { facts ->
                    assertFailsWith<Throwable> { stage.play(plans, Hands.standard.with(Numb), listOf(facts)) }
                }
            }
        assertTrue(
            page.substringAfter("<h2>Found</h2>").trim().startsWith("<ul>\n<li><b class=\"bad\">Stopped</b> at "),
        )
        assertContains(page, "0 of 1 walks ended")
        assertContains(page, "src=\"$ROAD/lost.png\"")
        assertTrue(File(home, "$ROAD/lost.png").length() > 0)
    }

    private fun WalkFacts.Evening.standsOn(page: String) {
        val minutes =
            Reader.entries.map {
                time()
                    .of(it)
                    .all
                    .roundToInt()
            }
        assertTrue(minutes.last() > 0 && minutes == minutes.sorted(), "$minutes")
        assertContains(
            page,
            "<td>$number</td><td>$ROAD</td>" + minutes.joinToString("") { "<td>$it</td>" },
        )
        val missing =
            plan.pack.header.assetRefs
                .filter { it.placeholder }
        if (missing.isEmpty()) assertTrue("Nothing." in page.substringAfter("<h2>Not made yet</h2>"), "It says so")
        missing.forEach { assertContains(page, "<td>${it.kind}</td><td>${it.id}</td>") }
    }

    private fun walked(walk: (WalkStage, String) -> WalkFacts): String {
        var page = ""
        stage(camera = WalkCamera(File(home, ROAD), all = true)) { stage ->
            val facts = walk(stage, ROAD)
            page = WalkPage("mini", listOf(facts), home).write(Fixtures.read(WalkPage.SHEET)).readText()
        }
        return page
    }

    /** Finds nothing to touch. */
    private object Numb : Hand {
        override val answers = setOf(Ways.REPLY)

        override fun play(
            glass: Glass,
            asked: Asked,
        ) = throw Lost("Nothing here takes a finger")
    }

    private companion object {
        const val ROAD = "best"
    }
}
