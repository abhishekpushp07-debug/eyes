package studio.script.compiler

import studio.kernel.AssetId
import studio.script.compiler.emit.AssetManifest
import studio.script.model.StreamEffect
import studio.script.model.StreamTable
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** From what the writer types to what he reads. */
@Suppress("MagicNumber")
internal class StreamRulesTest {
    private fun faults(
        vararg more: String,
        open: String = "23:10 · Beam · Ines is live",
        script: String = ROOM,
    ): List<String> =
        FeedTitle(
            Evening(script, "[[stream]]\napp = \"beam\"\nopen = 'event(\"$open\")'\n${more.joinToString("\n")}\n"),
        ).faults

    private fun captions(line: String) = "captions = ['$line']"

    private fun outside(line: Int) = "e1.bind.toml:4 Line $line is outside the broadcast, which opens on line 3"

    @Test
    fun theExampleOfThePageIsRight() {
        val title = FeedTitle(Evening(ROOM, FeedTitle.example("stream")))
        assertEquals(emptyList(), title.faults)
        val stream =
            assertNotNull(
                StreamTable.TABLE.of(
                    title.season.episodes
                        .single()
                        .pack,
                ),
            ).stream.single()
        assertEquals(
            listOf(
                title.pc(3),
                title.pc(4),
                title.pc(7),
                title.pc(9),
            ),
            listOf(stream.open, stream.captions.single(), stream.effects.single().at, stream.end).map {
                it?.pc
            },
        )
        assertEquals(StreamEffect.LightsDown, stream.effects.single().show)
    }

    /** The phone gets the name of the film and the film itself. */
    @Test
    fun aBroadcastMayHaveAFilm() {
        val rows = "[[stream]]\napp = \"beam\"\nopen = 'event(\"23:10 · Beam · Ines is live\")'\nclip = \"window\"\n"
        val title = FeedTitle(Evening(ROOM, rows))
        assertEquals(emptyList(), title.faults)
        val pack =
            title.season.episodes
                .single()
                .pack
        assertEquals(
            AssetId("window"),
            StreamTable.TABLE
                .of(pack)
                ?.stream
                ?.single()
                ?.clip,
        )
        assertTrue("window" in title.read { AssetManifest.collect(it).missing }, "a release asks for the file")
    }

    @Test
    fun aBroadcastOpensWithANoticeOfItsApp() {
        val example = "like * 21:04 · Beam · Name is live"
        assertEquals(listOf("e1.bind.toml:3 Line 2 is not a notice of Beam, $example"), faults(open = "A bell"))
        assertEquals(emptyList(), faults(open = "Beam · Ines is live again"))
        val rows = "[[stream]]\napp = \"board\"\nopen = 'event(\"A bell\")'\n"
        assertEquals(
            listOf("e1.bind.toml:2 'board' has kind = \"social\". A broadcast needs kind = \"stream\""),
            FeedTitle(Evening(ROOM, rows)).faults,
        )
    }

    @Test
    fun aMessageIsNoCaption() {
        assertEquals(
            listOf(
                "e1.bind.toml:4 Line 6 does not tell what the picture shows. " +
                    "What people write in the room are messages and need no block",
            ),
            faults(captions("message(bruno, \"Is that\")")),
        )
    }

    @Test
    fun everyLineStandsBetweenTheFirstAndTheLast() {
        assertEquals(listOf(outside(2)), faults(captions("event(\"A bell\")")))
        val end = "end = 'event(\"The lamp goes out\")'"
        assertEquals(listOf(outside(8) + " and ends on line 7"), faults(captions("event(\"The room\")"), end))
        assertEquals(emptyList(), faults(captions("event(\"The lamp goes out\")"), end))
        assertEquals(listOf(outside(2)), faults("end = 'event(\"A bell\")'").map { it.substringBefore(" and ends") })
        assertEquals(listOf(outside(2)), faults("effects = [{ at = 'event(\"A bell\")', show = \"cut\" }]"))
    }

    /** An effect that no phone knows would never show, so the writer reads the ones there are. */
    @Test
    fun anEffectOutsideTheSetIsRefused() {
        val fault = { show: String -> faults("effects = [{ at = 'event(\"The lamp goes out\")', show = \"$show\" }]") }
        for (known in listOf("lights-down", "white-out", "cut")) assertEquals(emptyList(), fault(known), known)
        assertEquals(listOf("e1.bind.toml:4 Expected one of lights-down, white-out, cut"), fault("blackout"))
        assertEquals(1, fault("LightsDown").size, "the name in our code is none for the writer")
    }

    @Test
    fun aSceneInAnotherPlaceEndsTheBroadcast() {
        fun caption(vararg between: String) =
            faults(
                captions("event(\"Ines waves\")"),
                script =
                    (
                        listOf(
                            "* 23:00 · You are at the quay · Rain.",
                            "* 23:10 · Beam · Ines is live",
                        ) + between + "* Ines waves."
                    ).joinToString("\n"),
            )
        assertEquals(emptyList(), caption("* 23:12 · You are at the quay · The rain stops."))
        assertEquals(
            listOf(
                "e1.bind.toml:4 Line 4 goes to another place and ends the broadcast, so line 5 never shows",
            ),
            caption("* 23:12 · You are at the stairs · Dark."),
        )
        val home = "* 23:01 · You are at the stairs · Dark."
        val live = "* 23:10 · Beam · Ines is live"
        val back = listOf("* 23:00 · You are at the quay · Rain.", home, live, "* 23:12 · You are at the quay · Rain.")
        assertEquals(
            1,
            faults(captions("event(\"Ines waves\")"), script = back.plus("* Ines waves.").joinToString("\n")).size,
        )
        val aside =
            arrayOf(
                "? Go?",
                "- [ok] Yes => You go. {GO}",
                "- [ok] No => You stay. {STAY}",
                "% IF GO | You are on the way.",
                "* 23:12 · You are at the stairs · Dark.",
                "% END",
            )
        assertEquals(emptyList(), caption(*aside), "Whoever stayed still sees it")
        val gone =
            listOf("* 23:00 · You are at the quay · Rain.", *aside, live, "* 23:15 · You are at the quay · Rain.")
        val stayed = faults(captions("event(\"Ines waves\")"), script = gone.plus("* Ines waves.").joinToString("\n"))
        assertEquals(emptyList(), stayed, "Whoever stayed was at the quay all the time")
    }

    private companion object {
        const val ROOM = """
            * A bell rings below.
            * 23:10 · Beam · Ines is live · 61,204 watching
            * Ines holds up a key. The chat fills with "🔑🔑 🔥". She smiles.
            @ Bruno
            23:12 Bruno: Is that yours?
            * The lamp goes out.
            * The room is dark.
            * Beam · The broadcast has ended.
            * Beam · Ines is live again.
        """
    }
}
