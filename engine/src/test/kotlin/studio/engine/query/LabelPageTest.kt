package studio.engine.query

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import studio.engine.HandOverStory
import studio.engine.HandOverStory.Companion.ASH
import studio.engine.HandOverStory.Companion.KIT
import studio.engine.sample
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.StoryDate
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.ThreadDef
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileDetails
import studio.script.model.ir.FileOrigin
import studio.script.model.ir.FileVisibility
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** What the player reads on a label: every line as it was written, and no name of somebody he has not met. */
@Suppress("MagicNumber") // Days, and items of the small stories written beside them.
internal class LabelPageTest {
    private val home = sample().second.header
    private val hands =
        listOf(
            listOf("23:10", "From the counter", "Ona", "23:40"),
            listOf("23:40", "Front desk", "rask", "Rask was here"),
            listOf("06:10", "Rask", "Tove", "still here"),
            listOf("07:00", "Player", "+00 100", "07:30"),
        )

    @Test
    fun theLinesStandAsTheyWereWrittenWithTheirDay() {
        val page = assertNotNull(Ledgers.page(story().frame(), paper()))
        assertEquals<List<String>>(listOf("Taken by", "Until"), page.columns)
        val first = StoryDate(2031, 3, 1)
        assertEquals(listOf(first, first, StoryDate(2031, 3, 2), StoryDate(2031, 3, 2)), page.lines.map { it.at.date })
        assertEquals(listOf("23:10", "23:40", "06:10", "07:00"), page.lines.map { it.at.clock.format() })
        assertEquals(listOf("From the counter", "Ona", "23:40"), page.lines.first().words())
    }

    @Test
    fun theHandOfAStrangerCannotBeReadInAnyCell() {
        val page = assertNotNull(Ledgers.page(story().frame(), paper()))
        assertEquals(listOf("Front desk", null, "Rask was here"), page.lines[1].words(), "a sentence is no signature")
        assertEquals(listOf(null, null, "still here"), page.lines[2].words())
        assertEquals(listOf("Player", "+00 100", "07:30"), page.lines[3].words(), "his own, and a number")
    }

    /** Two scrawls are one hand or two, and he may see that much. */
    @Test
    fun aHandIsKnownAgainOnTheSamePage() {
        val lines = assertNotNull(Ledgers.page(story().frame(), paper())).lines
        assertEquals(lines[1].cells[1], lines[2].cells[0])
        val hands = lines.flatMap { it.cells }.filter { it.words == null }.map { it.hand }
        assertEquals(listOf(0, 0, 1), hands, "the first scrawl, again, and another")
    }

    @Test
    fun aStrangerWhoIsCalledLikeAFriendIsReadAsTheFriend() {
        val twin = watchCast.contacts + Contact(ContactId("twin"), "Ona")
        val page = Ledgers.page(story(cast = Cast(twin, watchCast.threads)).frame(), paper())
        assertEquals(
            "Ona",
            page
                ?.lines
                ?.first()
                ?.cells
                ?.get(1)
                ?.words,
        )
    }

    @Test
    fun whoeverSignsWithAnotherNameOfHisIsNoLessAStranger() {
        val people = watchCast.contacts.map { if (it.id == RASK) Contact(RASK, "Somebody", listOf("Rask")) else it }
        val page = assertNotNull(Ledgers.page(story(cast = Cast(people, watchCast.threads)).frame(), paper()))
        assertEquals(listOf("Front desk", null, "Rask was here"), page.lines[1].words())
    }

    /** Rask has no conversation with him. He opens the door. */
    @Test
    fun whoeverStoodBeforeHimHasAName() {
        val met = story(Op.Enter(OpContext.InScene), say(RASK, "Come in."))
        assertNull(
            Ledgers
                .page(met.frame(1), paper())
                ?.lines
                ?.get(1)
                ?.cells
                ?.get(1)
                ?.words,
            "not yet",
        )
        assertEquals(
            "rask",
            Ledgers
                .page(met.frame(), paper())
                ?.lines
                ?.get(1)
                ?.cells
                ?.get(1)
                ?.words,
        )
    }

    /** Tove has a chat on the second phone only. Whoever has held it can read her name on a paper, whatever he holds now. */
    @Test
    fun aNameLearnedOnAnotherPhoneCanBeRead() {
        val (there, back) = HandOverStory().run { handOver(KIT, null) to handOver(ASH, null) }
        val old =
            watchCast.threads
                .first {
                    it.id == TOVE_CHAT
                }.run { ThreadDef(id, written, kind, title, host, members, true) }
        val cast = Cast(watchCast.contacts, watchCast.threads.filter { it.id != TOVE_CHAT } + old)
        val away = story(there, back, cast = cast, elsewhere = listOf(TOVE_CHAT))
        assertEquals(
            listOf(null, "Tove", "Tove"),
            (1..3).map { row ->
                Ledgers
                    .page(away.frame(row), paper())
                    ?.lines
                    ?.get(2)
                    ?.cells
                    ?.get(1)
                    ?.words
            },
        )
    }

    /** A scrawl is somebody he has not met. Whoever stood at his door last night is no such person. */
    @Test
    fun whomHeMetLastEveningSignsWithAName() {
        val door = story(Op.Enter(OpContext.InScene), say(RASK, "Come in.")).pack
        twoEvenings(door, story().pack) { session ->
            val frame = session.state.value
            val paper = paper(log("desk", home.episode + 1))
            assertEquals(
                listOf("Front desk", null, "Rask was here"),
                Ledgers
                    .page(frame, paper)
                    ?.lines
                    ?.get(1)
                    ?.words(),
            )
            val met = wait { Ledgers.met(session, frame) }
            assertEquals(setOf(ONA, RASK), met)
            val lines = assertNotNull(Ledgers.page(frame, paper, met)).lines
            assertEquals(listOf("Front desk", "rask", "Rask was here"), lines[1].words())
            assertEquals(listOf("Rask", null, "still here"), lines[2].words(), "Tove is a stranger still")
            assertEquals(emptySet(), wait { Ledgers.met(session, frame.copy(playback = frame.playback.dec())) })
            assertEquals(met, wait { Ledgers.met(session, frame) }, "a frame of another run changes nothing")
        }
    }

    @Test
    fun onlyARegisterOfThisEpisodeHasLines() {
        val frame = story().frame()
        assertNull(Ledgers.page(frame, paper(FileContent.OldChat(TOVE_CHAT))))
        assertNull(Ledgers.page(frame, paper(log("desk", home.episode + 1))))
        assertNull(Ledgers.page(frame, paper(log("other", home.episode))))
    }

    /** He still has the thing, so the paper on it cannot have been wiped over night. */
    @Test
    fun thePaperOfAnEarlierEpisodeStillHasItsLines() {
        val before = home.episode - 1
        val kept = mapOf("log.${home.season.value}.$before.desk" to register())
        val today = assertNotNull(Ledgers.page(story().frame(), paper()))
        assertEquals(today, Ledgers.page(story(direction = kept).frame(), paper(log("desk", before))))
        val frame = story(direction = kept + ("log.desk" to register())).frame()
        assertNull(Ledgers.page(frame, paper(log("desk", before - 1))), "two of one name are two papers")
        val wrong = mapOf("log.${home.season.value}.$before.other" to register())
        assertNull(Ledgers.page(story(direction = wrong).frame(), paper(log("other", before))), "another page")
    }

    private fun Ledgers.Line.words(): List<String?> = cells.map { it.words }

    private fun story(
        vararg more: Op,
        cast: Cast = watchCast,
        direction: Map<String, JsonObject> = mapOf("log.desk" to register()),
        elsewhere: List<ThreadId> = emptyList(),
    ) = WatchStory(
        emptyList(),
        listOf(inThread(ONA_CHAT), say(ONA, "Look")) + more,
        direction = direction,
        cast = cast,
        elsewhere = elsewhere,
    )

    private fun log(
        id: String,
        episode: Int,
    ) = FileContent.Log(id, FileOrigin(home.season, episode))

    private fun paper(content: FileContent = log("desk", home.episode)) =
        FileDef(
            AssetId("bag"),
            FileDetails("harbour", "Bag 31", StoryDate(2031, 3, 1)),
            content,
            FileVisibility.Always,
        )

    private fun register(): JsonObject =
        buildJsonObject {
            put("id", "desk")
            put("columns", texts(listOf("Taken by", "Until")))
            val rows =
                buildJsonArray {
                    for (hand in hands) {
                        val row =
                            buildJsonObject {
                                put("time", hand[0])
                                put("text", hand[1])
                                put("cells", texts(hand.drop(2)))
                            }
                        add(row)
                    }
                }
            put("rows", rows)
        }

    private fun texts(values: List<String>) = buildJsonArray { for (value in values) add(JsonPrimitive(value)) }
}
