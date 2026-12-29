package studio.engine

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toPersistentList
import studio.engine.director.DirectorState
import studio.engine.director.RevealedWorld
import studio.engine.query.hasPinRoom
import studio.engine.save.SaveCodec
import studio.engine.save.SaveFile
import studio.engine.session.Intent
import studio.engine.session.MAX_ENTRIES
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.ViewState
import studio.engine.session.ViewState.Look
import studio.engine.session.ViewState.Ordering
import studio.engine.session.ViewState.PagePin
import studio.engine.session.ViewState.PhoneView
import studio.engine.session.ViewState.Player
import studio.engine.session.ViewState.Writing
import studio.engine.session.viewAfter
import studio.engine.world.EpisodeKey
import studio.engine.world.PLAYER_PIN_LIMIT
import studio.engine.world.World
import studio.kernel.AssetId
import studio.kernel.Outcome
import studio.kernel.PhoneId
import studio.kernel.ProblemCode
import studio.kernel.SaveFormat
import studio.kernel.SeasonId
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.model.CanonicalJson
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Target
import studio.script.model.story.PhoneTurns
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** What format 3 adds to a save: fields for every phase of the third book, each absent until it is used. */
internal class SavedPlayerTest {
    private val file = miniSave()
    private val place = PhoneView("app/files", ThreadId("nell"), LINE)
    private val full =
        Player(
            coached = persistentListOf("compare"),
            phones = persistentMapOf(PhoneId("first") to place),
            rowPins = persistentListOf(LogRowTarget(AssetId("register"), ONE)),
            watched = persistentSetOf("reel"),
            reelAt = MANY,
            callsThrough = TWO,
            looks = persistentListOf(Look("s1", ONE, PhoneId("second"), Target.Text("0000"), since = MANY)),
            laid = persistentListOf(LINE),
            writing = Writing(TWO, persistentListOf("saw", "~nine")),
            ordering = Ordering(ONE, LINE, given = false),
            creditsSeen = true,
        )

    @Test
    fun eachFieldIsWrittenOnlyOnceItIsSet() {
        val alone =
            mapOf(
                "phones" to Player(phones = full.phones),
                "rowPins" to Player(rowPins = full.rowPins),
                "watched" to Player(watched = full.watched),
                "reelAt" to Player(reelAt = full.reelAt),
                "callsThrough" to Player(callsThrough = full.callsThrough),
                "looks" to Player(looks = full.looks),
                "laid" to Player(laid = full.laid),
                "writing" to Player(writing = full.writing),
                "ordering" to Player(ordering = full.ordering),
                "creditsSeen" to Player(creditsSeen = true),
            )
        assertFalse("\"player\"" in json(Player()))
        for ((field, player) in alone) {
            val written = json(player)
            assertEquals(listOf(field), alone.keys.filter { "\"$it\"" in written })
            assertEquals(player, decoded(written).getOrNull()?.view?.player)
        }
        assertEquals(full, decoded(json(full)).getOrNull()?.view?.player)
    }

    @Test
    fun aDamagedFieldIsACorruptSaveAndNeverAnException() {
        val good = json(full)
        val long = "x".repeat(MANY)
        val crowd = (ONE..MANY).joinToString(",") { "\"p$it\"" }
        val damaged =
            listOf(
                "[\"reel\"]" to "[\" \"]",
                "[\"reel\"]" to "[\"$long\"]",
                "[\"reel\"]" to "[$crowd]",
                "[\"reel\"]" to "{\"reel\":1}",
                "\"reelAt\":$MANY" to "\"reelAt\":-1",
                "\"reelAt\":$MANY" to "\"reelAt\":9223372036854775808",
                "\"callsThrough\":2" to "\"callsThrough\":-1",
                "\"season\":\"s1\",\"since\"" to "\"season\":\"\",\"since\"",
                "\"since\":$MANY" to "\"since\":-1",
                "\"episode\":1,\"phone\":\"second\"" to "\"episode\":0,\"phone\":\"second\"",
                "\"phone\":\"second\"" to "\"phone\":\"Second Phone\"",
                "\"type\":\"text\"" to "\"type\":\"unheard\"",
                "\"~nine\"" to "\"\"",
                "\"writing\":{\"ask\":2" to "\"writing\":{\"ask\":-2",
                "\"ordering\":{\"ask\":1" to "\"ordering\":{\"ask\":-1",
                "\"given\":false" to "\"given\":\"perhaps\"",
                "\"file\":\"register\",\"number\":1" to "\"file\":\"register\",\"number\":0",
                "\"register\"" to "\"../register\"",
                "\"route\":\"app/files\"" to "\"route\":\"\"",
                "\"thread\":\"nell\"}}" to "\"thread\":\"Not a chat\"}}",
                "\"phones\":{\"first\"" to "\"phones\":{\"First Phone\"",
            )
        for ((before, after) in damaged + tooMany(good)) {
            val broken = good.replace(before, after)
            assertNotEquals(good, broken, before)
            val problem = assertIs<Outcome.Err>(decoded(broken), after.take(PRINTED)).problems.single()
            assertEquals(ProblemCode.SAVE_CORRUPT, problem.code)
        }
    }

    /** One entry too many in each list. The last one that fits is read. */
    private fun tooMany(good: String): List<Pair<String, String>> {
        val looks = Player(looks = List(MAX_ENTRIES) { full.looks.single() }.toPersistentList())
        val laid = Player(laid = List(MAX_ENTRIES) { LINE }.toPersistentList())
        return listOf("looks" to looks, "laid" to laid).map { (field, player) ->
            assertEquals(player, decoded(json(player)).getOrNull()?.view?.player)
            val entry = assertNotNull(Regex("\"$field\":\\[(.*?})]").find(good)).groupValues.last()
            "\"$field\":[$entry]" to "\"$field\":[${List(MAX_ENTRIES.inc()) { entry }.joinToString(",")}]"
        }
    }

    /** An older app compares only the number in the envelope. It must not reach the fields it does not know. */
    @Test
    fun anOlderAppReadsTheNumberBeforeAnyNewField() {
        val bytes = SaveCodec.envelope(SaveFormat.CURRENT.inc(), "{\"unheard\":true}".encodeToByteArray())
        val problem = assertIs<Outcome.Err>(SaveCodec.decode(bytes)).problems.single()
        assertEquals(ProblemCode.SAVE_FORMAT_TOO_NEW, problem.code)
    }

    @Test
    fun onlyWhatStaysTrueCrossesAnEpisodeBorder() {
        val page = PagePin("s1", ONE, ONE)
        val other = Look("s0", TWO, PhoneId("first"), LINE)
        val looks = full.looks.adding(other).adding(other.copy(season = "s1"))
        val before = full.copy(pagePins = persistentListOf(page), linePins = persistentListOf(LINE), looks = looks)
        val next = ViewState(before).starting(EpisodeKey(TitleId("mini"), SeasonId("s1"), TWO))
        val expected =
            Player(
                coached = full.coached,
                pagePins = persistentListOf(page),
                watched = full.watched,
                looks = looks.removingAt(looks.lastIndex),
            )
        assertEquals(ViewState(expected), next)
    }

    @Test
    fun aLookIsKeptOnThePhoneInHandAndNeverPlayed() {
        val (title, pack) = sample()
        val turns =
            PhoneTurns(
                PhoneId("first"),
                title.cast.contacts
                    .first()
                    .id,
            )
        val phones = pack.withTables(mapOf(PhoneTurns.TABLE.name to PhoneTurns.TABLE.encode(turns)))
        for ((episode, count) in listOf(pack to NONE, phones to TWO)) {
            (title to episode).sessionClock().use { time ->
                time.perform(Intent.Unlock())
                val session = time.director
                val playback = session.state.value.playback
                repeat(TWO) { time.perform(Intent.Look(playback, LINE)) }
                time.perform(Intent.Look(playback.dec(), LINE))
                val look = Look(pack.header.season.value, pack.header.episode, PhoneId("first"), LINE)
                assertEquals(List(count) { look }, session.state.value.viewState.player.looks)
                assertTrue(session.journal.inputs.isEmpty())
                val looks = List(MAX_ENTRIES.dec()) { LINE }.map { look }.toPersistentList()
                val nearly = session.state.value.run { copy(viewState = ViewState(Player(looks = looks))) }
                val last = nearly.copy(viewState = nearly.looked(playback))
                assertEquals(MAX_ENTRIES.takeIf { count > NONE } ?: looks.size, last.viewState.player.looks.size)
                assertEquals(last.viewState, last.looked(playback))
            }
        }
    }

    @Test
    fun aSavedRowTakesOneOfTheSharedPinPlaces() {
        val (title, pack) = sample()
        val world = World.start(title, pack)
        val rows = List(PLAYER_PIN_LIMIT) { LogRowTarget(AssetId("register"), it.inc()) }.toPersistentList()

        fun room(player: Player): Boolean =
            SessionState(
                RevealedWorld(world, world.seq, pack),
                DirectorState(),
                SessionStatus.PLAYING,
                viewState = ViewState(player),
            ).hasPinRoom()
        assertFalse(room(Player(rowPins = rows)))
        assertTrue(room(Player(rowPins = rows.removingAt(rows.lastIndex))))
        assertFalse(room(Player(rowPins = rows.removingAt(rows.lastIndex), linePins = persistentListOf(LINE))))
    }

    private fun SessionState.looked(playback: Long): ViewState =
        assertNotNull(viewAfter(Intent.Look(playback, LINE), director, sample().first.manifest))

    private fun json(player: Player): String =
        CanonicalJson.encode(SaveFile.serializer(), file.copy(view = ViewState(player))).decodeToString()

    private fun decoded(json: String): Outcome<SaveFile> =
        SaveCodec.decode(SaveCodec.envelope(SaveFormat.CURRENT, json.encodeToByteArray()))

    private companion object {
        const val NONE = 0
        const val ONE = 1
        const val TWO = 2
        const val MANY = 5_000
        const val PRINTED = 60
        val LINE = Target.Line(AssetId("report"), ONE)
    }
}
