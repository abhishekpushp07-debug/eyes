package studio.engine.casefile

import studio.engine.query.CaseFile
import studio.engine.session.History
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.story.SuspectTable
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** "You said so on day two", under the message that says who it was, and nowhere else. */
internal class EchoesTest {
    /** Each evening asks in its own words, so that he can say something else on each. On the first he always names Tarn. */
    private val packs =
        FourDays.packs.map { pack ->
            val words = "Whom on evening ${pack.header.episode}?"
            pack.with(pack.interactions.map { if (it.tool == SuspectTable.NIGHT) it.asking(words) else it })
        }

    private fun season(
        second: Int,
        third: Int,
        from: List<EpisodePack> = packs,
    ) = FourDays(mapOf("evening 2" to second, "evening 3" to third), from).play()

    private fun Season.echoes(
        evening: Int,
        from: List<EpisodePack> = packs,
    ): CaseFile.Echoes {
        val history = History(FourDays().title) { from[it.episode.dec()] }
        return book(evenings[evening.dec()].frame(), history).echoes(evening)
    }

    private fun Season.tonight(): Map<String, Int?> {
        val view = evenings.last().frame().view
        val rows =
            view.raw.threads.values
                .flatMap { it.items }
        return echoes(FourDays.LAST).tonight(view).entries.associate { (row, said) ->
            val bubble = rows.single { it.seq == row } as Item.Bubble
            (bubble.body as Body.Text).text to said.day
        }
    }

    @Test
    fun onlyWhoeverNamedHimReadsThatHeSaidSo() {
        assertEquals(
            mapOf<String, Int?>(LINE to FourDays.SECOND),
            season(SEDGE, SEDGE).tonight(),
            "the first of two days",
        )
        assertEquals(mapOf<String, Int?>(LINE to FourDays.THIRD), season(WICK, SEDGE).tonight())
        assertEquals(mapOf<String, Int?>(LINE to FourDays.SECOND), season(SEDGE, WICK).tonight(), "he said it once")
        assertEquals(emptyMap(), season(WICK, WICK).tonight(), "another one")
        assertEquals(emptyMap(), season(NOT_HIM, NOT_HIM).tonight(), "nobody")
    }

    /** Before the message comes nothing knows of the line. With it the line is there at once. */
    @Test
    fun itComesWithTheMessageAndNotBefore() {
        val season = season(SEDGE, SEDGE)
        val echoes = season.echoes(FourDays.LAST)
        val evening = season.evenings.last()
        val row =
            echoes
                .tonight(evening.frame().view)
                .keys
                .single()
        assertTrue(row > FourDays.FIRST)
        for (frame in evening.frames()) {
            assertEquals(row <= frame.view.revealed, row in echoes.tonight(frame.view), "row ${frame.view.revealed}")
        }
    }

    /** He scrolls back to an evening that is over. What he said only after the message does not stand under it. */
    @Test
    fun underAnOldMessageStandsWhatHeHadSaidByThen() {
        val told = FourDays.op(FourDays.THIRD, "The porter gave key 3").op
        val days =
            packs.map { pack ->
                val table = SuspectTable.TABLE.of(pack)
                if (pack.header.episode != FourDays.THIRD || table == null) return@map pack
                val line = SuspectTable.Told(ContactId("sedge"), told)
                val rows = SuspectTable.TABLE.encode(table.copy(told = listOf(line)))
                pack.with(pack.interactions, pack.direction + (SuspectTable.TABLE.name to rows))
            }
        for ((second, day) in listOf(SEDGE to FourDays.SECOND, NOT_HIM to null)) {
            val season = season(second, SEDGE, days)
            val third = season.evenings[FourDays.SECOND]
            val row = checkNotNull(third.frame().view.playedAt(told))
            val echoes = season.echoes(FourDays.LAST, days)
            assertEquals(day, echoes.before(FourDays.THIRD, row)?.day)
            assertNull(echoes.before(FourDays.THIRD, row.inc()))
            assertNull(echoes.before(FourDays.SECOND, row))
            assertEquals(day, season.echoes(FourDays.THIRD, days).tonight(third.frame().view)[row]?.day)
        }
    }

    private fun InteractionDef.asking(words: String) =
        InteractionDef(present, tool, resolve, words, anchor, options, closesAt)

    private companion object {
        const val LINE = "I took the folder. It has my own letters in it."

        // The places of the names on the second and the third evening.
        const val WICK = 1
        const val SEDGE = 2
        const val NOT_HIM = 3
    }
}
