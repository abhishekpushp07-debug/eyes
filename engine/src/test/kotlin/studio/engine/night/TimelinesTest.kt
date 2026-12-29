package studio.engine.night

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.putJsonArray
import studio.engine.director.Pace
import studio.engine.query.Timelines
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.kernel.AppId
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.PinId
import studio.kernel.PlaceId
import studio.kernel.SeasonId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.model.AppDef
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.TitleManifest
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileDetails
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.FileFolder
import studio.script.model.ir.FileOrigin
import studio.script.model.ir.FileVisibility
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.Phrase
import studio.script.model.ir.PinDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.script.model.story.LaneId
import studio.script.model.story.TimelineTable
import studio.testkit.VirtualDirector
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** One evening: a neighbour writes, a guard's book is copied, and only later somebody says that its clock runs fast. */
internal class TimelinesTest {
    @Test
    fun aThingIsOnTheLineOnlyWhenItIsKept() =
        evening { night ->
            assertEquals("", night.lines())
            night.keep("home")
            assertEquals("neighbour 21:00 home", night.lines())
            night.keepLine()
            assertEquals("guard 21:29 Out by the gate | neighbour 21:00 home", night.lines())
            night.play(Input.DropPin(NEIGHBOUR, night.seq("home")))
            assertEquals("guard 21:29 Out by the gate", night.lines())
        }

    @Test
    fun aKeptRowOfARegisterStandsOnTheLineAndADroppedOneDoesNot() =
        evening { night ->
            night.keepRow()
            assertEquals("desk 21:15 In", night.lines())
            val (entry) = night.board().entries
            assertEquals("Desk phone" to RING, entry.from to entry.source)
            night.keepRow(saved = false)
            assertEquals("", night.lines())
        }

    @Test
    fun aClueStandsWhereTheWriterPutsItAndCarriesItsWords() =
        evening { night ->
            night.goOn()
            assertEquals("guard 21:29 A torn ticket", night.lines())
            val (entry) = night.board().entries
            assertEquals("Ticket" to Target.Pin(CLUE), entry.from to entry.source)
        }

    /** Whatever he reads on the line is a word of the story. No name of ours is ever shown to him. */
    @Test
    fun threadsPlacesAndClocksCarryTheWordsThatHeReads() =
        evening { night ->
            night.keepLine()
            night.keepRow()
            night.goOn()
            night.play(Input.SavePin(HIDDEN, night.seq("Stop", HIDDEN)))
            val board = night.board()
            assertEquals(listOf("Guard", "Desk phone", "••••"), board.lanes.map { it.name })
            assertEquals(listOf("East gate", null, null, null), board.entries.map { it.place })
            val told = checkNotNull(board.told(board.clocks.single()))
            assertEquals("N" to "That clock runs fast, seven minutes", told.from to told.text)
        }

    @Test
    fun aClockIsKnownWithTheSentenceThatTellsItAndNotOneItemEarlier() =
        evening { night ->
            night.keepLine()
            assertTrue(night.board().clocks.isEmpty())
            night.goOn()
            val board = night.board()
            assertEquals(BOOK to "Guard's book", board.clocks.single().let { it.id to it.name })
            val before = board.facts()
            val after = board.facts(setOf(BOOK))
            assertEquals("21:29 21:22", "${before.first().at.clock} ${after.first().at.clock}")
            assertEquals(before.map { it.shown }, after.map { it.shown })
        }

    /** The writer's word replaces what a message says by itself: it speaks of another person at another time. */
    @Test
    fun aStatementAboutSomebodyElseStandsOnThatPersonsThread() =
        evening { night ->
            night.goOn()
            night.keep("I saw him")
            assertEquals("guard 21:10 I saw him at ten past nine | guard 21:29 A torn ticket", night.lines())
        }

    /** Row four of the finished paper is row four for everybody, whatever he found first. */
    @Test
    fun theOrderOfKeepingLeavesNoTrace() {
        val words = listOf("home", "I saw him", "runs fast")
        val (first, last) = listOf(words, words.reversed()).map(::keptInOrder)
        assertEquals(first, last)
        // What the writer states in the order of his table, then the messages that speak for themselves.
        val stated = listOf("A torn ticket", "I saw him at ten past nine")
        assertEquals(stated + listOf("home", "That clock runs fast, seven minutes"), first)
    }

    /** One phrase or three of the same message: it was said once, and it stands there once, in full. */
    @Test
    fun aPhraseBringsItsWholeMessageOnce() =
        evening { night ->
            night.goOn()
            val seq = night.seq(SEEN)
            for (words in listOf("ten past nine", "I saw him")) {
                night.play(Input.SavePin(NEIGHBOUR, seq, Phrase(Target.Message(NEIGHBOUR, SEEN), words)))
                assertEquals("guard 21:10 $SEEN | guard 21:29 A torn ticket", night.lines())
            }
            night.keep(SEEN)
            assertEquals("guard 21:10 $SEEN | guard 21:29 A torn ticket", night.lines())
        }

    /** Somebody repeats the sentence inside his own. That is his own word at his own minute, and nobody was seen. */
    @Test
    fun aMessageThatRepeatsTheWordsIsNotTheFact() =
        evening { night ->
            night.goOn()
            night.keep("Who says that?")
            val own = "neighbour 22:05 Who says that? $SEEN, and nothing more"
            assertEquals("guard 21:29 A torn ticket | $own", night.lines())
        }

    @Test
    fun aClockIsToldByALineByARowOrFromTheFirstMinute() {
        val told = listOf(GATE, RING, null, Target.Line(GATE.file, FAR), RING.copy(number = FAR), Target.Pin(CLUE))
        val known =
            told.map { source ->
                val clocks = nightTable.clocks.map { it.copy(told = source) }
                Night(nightPack(nightTable.copy(clocks = clocks))).use { night ->
                    night.board().let { board -> board.clocks.map { board.told(it)?.text } }
                }
            }
        val nobody = emptyList<String?>()
        assertEquals(
            listOf(listOf("Out by the gate"), listOf("21:15 · In"), listOf(null), nobody, nobody, nobody),
            known,
        )
    }

    /** The contact behind a number is known to the pack and not to the player. */
    @Test
    fun aNumberWithoutANameKeepsItsOwnThread() =
        evening { night ->
            night.play(Input.SavePin(HIDDEN, night.seq("Stop", HIDDEN)))
            val lane = night.board().lanes.single()
            assertNull(lane.contact)
            assertTrue("guard" !in "${lane.id} ${lane.name} ${night.board().entries.single().from}")
        }

    /** The writer may have called a person's line by the name of the very thread that must not give him away. */
    @Test
    fun aNumberNeverFallsOnToThePersonsOwnThread() {
        val his = nightTable.lanes.first()
        val lane = LaneId(HIDDEN.value)
        val facts = nightTable.facts.map { if (it.lane == his.id) it.copy(lane = lane) else it }
        val table =
            nightTable.copy(
                lanes =
                    nightTable.lanes.map {
                        if (it ==
                            his
                        ) {
                            it.copy(id = lane)
                        } else {
                            it
                        }
                    },
                facts = facts,
            )
        Night(nightPack(table)).use { night ->
            night.keepLine()
            night.play(Input.SavePin(HIDDEN, night.seq("Stop", HIDDEN)))
            assertEquals(listOf(his.contact, null), night.board().lanes.map { it.contact })
        }
    }

    /** What a voice note says is known to who has listened to it. The line cannot know whether he has. */
    @Test
    fun aVoiceNoteDoesNotSayItsWords() =
        evening { night ->
            night.goOn()
            night.keepVoice()
            val (_, voice) = night.board().entries
            assertTrue("blood" !in voice.text && voice.text.isNotBlank(), voice.text)
            assertTrue("blood" !in voice.source.toString())
        }

    @Test
    fun theLineHoldsItsSilencesAndItsContradictions() =
        evening { night ->
            night.goOn()
            night.keep("I saw him")
            night.keepLine()
            val board = night.board()
            assertEquals("I saw him at ten past nine", (board.entries.last().source as Target.Message).fragment)
            assertEquals("21:10-21:29", board.gaps().joinToString { "${it.at.clock}-${it.until.clock}" })
            val turned = board.gaps(setOf(BOOK))
            assertEquals("21:10-21:22", turned.joinToString { "${it.at.clock}-${it.until.clock}" })
            assertEquals(listOf(GATE), board.clashes().map { it.second.source })
        }

    @Test
    fun anOldFrameAnotherEpisodeAndATitleWithoutATableGiveNothing() =
        evening { night ->
            night.keep("home")
            val old = night.session.state.value
            night.keepLine()
            assertTrue(night.isEmpty(night.timelines, old))
            val tomorrow =
                with(night.pack) { EpisodePack(header.copy(episode = header.episode.inc()), ops, interactions) }
            val other = checkNotNull(Timelines.of(tomorrow.withTables(emptyMap(), night.pack.direction)))
            assertTrue(night.isEmpty(other, night.session.state.value))
            assertNull(Timelines.of(nightPack(table = null)))
        }

    private fun Night.isEmpty(
        timelines: Timelines,
        frame: SessionState,
    ) = timelines.board(session, frame).entries.isEmpty()

    private fun keptInOrder(words: List<String>): List<String> =
        evening { night ->
            night.goOn()
            words.forEach(night::keep)
            night.board().entries.map { it.text }
        }

    private companion object {
        const val FAR = 9
    }

    private fun <T> evening(test: (Night) -> T): T = Night().use(test)
}
