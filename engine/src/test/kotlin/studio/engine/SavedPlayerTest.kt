package studio.engine

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toPersistentList
import studio.engine.director.DirectorState
import studio.engine.director.RevealedWorld
import studio.engine.query.Timelines
import studio.engine.query.hasPinRoom
import studio.engine.save.SaveCodec
import studio.engine.save.SaveFile
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.ViewState
import studio.engine.session.ViewState.Look
import studio.engine.session.ViewState.Ordering
import studio.engine.session.ViewState.PagePin
import studio.engine.session.ViewState.PhoneView
import studio.engine.session.ViewState.Player
import studio.engine.session.ViewState.Writing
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
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** What format 3 adds to a save: fields for every phase of the third book, each absent until it is used. */
internal class SavedPlayerTest {
    private val file = miniSave()
    private val place = PhoneView("app/files", ThreadId("nell"), LINE, callsThrough = MANY, reelAt = ONE)
    private val hands = persistentListOf(ONE, TWO)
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
            kept = persistentListOf(Target.Hotspot(AssetId("room"), "door")),
            names = persistentMapOf("saved:nell:3:1" to "His alibi"),
            night =
                Timelines.Hand(
                    MINUTE,
                    CLOSE,
                    persistentSetOf("gate"),
                    persistentListOf("nell"),
                    hands,
                    silent = true,
                ),
        )

    @Test
    fun eachFieldIsWrittenOnlyOnceItIsSet() {
        val alone =
            mapOf(
                "phones" to Player(phones = persistentMapOf(PhoneId("first") to PhoneView("home"))),
                "rowPins" to Player(rowPins = full.rowPins),
                "watched" to Player(watched = full.watched),
                "reelAt" to Player(reelAt = full.reelAt),
                "callsThrough" to Player(callsThrough = full.callsThrough),
                "looks" to Player(looks = full.looks),
                "laid" to Player(laid = full.laid),
                "writing" to Player(writing = full.writing),
                "ordering" to Player(ordering = full.ordering),
                "kept" to Player(kept = full.kept),
                "names" to Player(names = full.names),
                "night" to Player(night = full.night),
            )
        assertFalse("\"player\"" in json(Player()))
        assertTrue("{\"route\":\"home\"}" in json(alone.getValue("phones")))
        for ((field, player) in alone) {
            val written = json(player)
            assertEquals(listOf(field), alone.keys.filter { "\"$it\"" in written })
            assertEquals(player, decoded(written).getOrNull()?.view?.player)
        }
        assertEquals(full, decoded(json(full)).getOrNull()?.view?.player)
    }

    /** The number of the format stays. What an app of last month has written simply says nothing about a line. */
    @Test
    fun aSaveFromBeforeTheLineOpensWithAnEmptyNight() {
        val before = json(full).replace(Regex(",\"night\":\\{[^}]*\\}"), "")
        assertFalse("night" in before)
        assertEquals(full.copy(night = null), decoded(before).getOrNull()?.view?.player)
    }

    @Test
    fun aDamagedNightIsACorruptSaveAndNeverAnException() =
        refused(
            "\"scale\":$CLOSE" to "\"scale\":0.0",
            "\"scale\":$CLOSE" to "\"scale\":1e999",
            "\"turned\":[\"gate\"]" to "\"turned\":\"gate\"",
        )

    @Test
    fun aDamagedFieldIsACorruptSaveAndNeverAnException() {
        val long = "x".repeat(MANY)
        val crowd = (ONE..MANY).joinToString(",") { "\"p$it\"" }
        refused(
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
            "\"kept\":[" to "\"kept\":[{\"type\":\"text\",\"folded\":\"typed\"},",
            "\"His alibi\"" to "\"His\\nalibi\"",
            "\"His alibi\"" to "\" \"",
            "\"type\":\"text\"" to "\"type\":\"unheard\"",
            "\"~nine\"" to "\"\"",
            "\"writing\":{\"ask\":2" to "\"writing\":{\"ask\":-2",
            "\"ordering\":{\"ask\":1" to "\"ordering\":{\"ask\":-1",
            "\"given\":false" to "\"given\":\"perhaps\"",
            "\"file\":\"register\",\"number\":1" to "\"file\":\"register\",\"number\":0",
            "\"register\"" to "\"../register\"",
            "\"route\":\"app/files\"" to "\"route\":\"\"",
            "\"thread\":\"nell\"}}" to "\"thread\":\"Not a chat\"}}",
            "\"callsThrough\":$MANY" to "\"callsThrough\":-1",
            "\"reelAt\":1," to "\"reelAt\":-1,",
            "\"phones\":{\"first\"" to "\"phones\":{\"First Phone\"",
        )
    }

    private fun refused(vararg damaged: Pair<String, String>) {
        val good = json(full)
        for ((before, after) in damaged) {
            val broken = good.replace(before, after)
            assertNotEquals(good, broken, before)
            val problem = assertIs<Outcome.Err>(decoded(broken), after.take(PRINTED)).problems.single()
            assertEquals(ProblemCode.SAVE_CORRUPT, problem.code)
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
        val other = Look("s0", TWO, PhoneId("first"), LINE, since = TWO)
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
        assertFalse(room(Player(rowPins = rows.removingAt(rows.lastIndex), kept = full.kept)))
    }

    private fun json(player: Player): String =
        CanonicalJson.encode(SaveFile.serializer(), file.copy(view = ViewState(player))).decodeToString()

    private fun decoded(json: String): Outcome<SaveFile> =
        SaveCodec.decode(SaveCodec.envelope(SaveFormat.CURRENT, json.encodeToByteArray()))

    private companion object {
        const val NONE = 0
        const val ONE = 1
        const val TWO = 2
        const val MANY = 5_000
        const val MINUTE = 30_611_304.5
        const val CLOSE = 2.5
        const val PRINTED = 60
        val LINE = Target.Line(AssetId("report"), ONE)
    }
}
