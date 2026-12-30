package studio.sim

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import studio.engine.world.World
import studio.kernel.AssetId
import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.kernel.PhoneId
import studio.kernel.PinId
import studio.kernel.SourceRef
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.lower.OpSourceMap
import studio.script.model.ir.AssetRef
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.story.Device
import studio.script.model.story.FilmDef
import studio.script.model.story.FilmSize
import studio.script.model.story.FilmStills
import studio.script.model.story.FilmStrip
import studio.script.model.story.FilmTable
import studio.script.model.story.PhonesTable
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Which way? The left one shows a film and an object. Then somebody asks about both. */
@Suppress("MagicNumber") // Seasons, and lines ten apart.
internal class FairMediaTest {
    private val title = LocalSimulation.mini.title
    private val mini = LocalPacks.mini.first().pack
    private val player = World.start(title, mini).player
    private val pin = mini.pins.first()
    private val left = FlagId("LEFT")
    private val still = """{"asset":"box-front","regions":[{"id":"lid"}]}"""
    private val model = """{"pin":"${pin.id}","asset":"box","stills":[$still]}"""
    private val film =
        FilmDef(
            AssetId("call"),
            FilmSize(100, 25, 960, 540),
            FilmStills(AssetId("call-poster"), FilmStrip(AssetId("call-strip"), 2, 2)),
        )

    private fun ask(
        vararg options: OptionDef,
        resolve: Resolution = Resolution.COMMIT,
    ) = InteractionDef(Presentation.REPLY, null, resolve, "Which?", null, options.toList())

    private fun touch(asset: String) = OptionDef("This", targets = listOf(Target.Hotspot(AssetId(asset), "lid")))

    /** [shown] stands before the two questions, on the left way only when [branch] is set. The first may be left [open]. */
    private fun episode(
        shown: List<Op>,
        branch: Boolean,
        open: Boolean = false,
    ): LoweredEpisode {
        val way = Op.JumpUnless(FlagExpr(listOf(FlagExpr.Term(left, false))), 2 + shown.size)
        val first = listOf(Op.Ask(0), if (branch) way else Op.Say(player, Body.Text("On.")))
        val ops = first + shown + listOf(Op.Ask(1), Op.Ask(2), Op.Lock("End", true))
        val about = ask(touch("call"), resolve = if (open) Resolution.OPTIONAL else Resolution.COMMIT)
        val ways = ask(OptionDef("Left", flags = listOf(left)), OptionDef("Right"))
        val seen = shown.indexOfFirst { (it as? Op.Say)?.body is Body.Media }.takeIf { it >= 0 }?.plus(2)
        val pack =
            EpisodePack(
                mini.header.copy(assetRefs = listOf(AssetRef("call", "clip", false, op = seen))),
                ops,
                listOf(ways, about, ask(touch("box"))),
                pins = listOf(pin),
                direction = mapOf("model.9" to parse(model)),
            ).withTables(emptyMap(), mapOf(FilmTable.TABLE.run { name to encode(FilmTable(listOf(film))) }))
        return LoweredEpisode(pack, OpSourceMap(ops.indices.map { SourceRef("e1.txt", it.inc() * 10) }))
    }

    private val both = listOf(Op.Say(player, Body.Media("video", caption = "Look")), Op.Grant(pin.id))

    @Test
    fun whatWasShownOnEveryRoadIsFair() =
        assertEquals(emptyList(), FairMedia(title, listOf(episode(both, branch = false))).unfair(50, 1))

    /** As the compiler binds it since films have rows: the message holds the film, and no reference says where it stands. */
    @Test
    fun aMessageThatHoldsTheFilmShowsIt() {
        val sent = listOf(Op.Say(player, Body.Media("video", assets = listOf(film.id))), Op.Grant(pin.id))

        fun said(branch: Boolean): List<String> {
            val whole = episode(sent, branch)
            val refs = listOf(AssetRef("call", "clip", false))
            val pack = whole.pack.withAssets(false, refs)
            return FairMedia(title, listOf(LoweredEpisode(pack, whole.sources))).unfair(50, 1)
        }
        assertEquals(emptyList(), said(branch = false))
        assertEquals(1, said(branch = true).count { "asks about film call" in it })
    }

    @Test
    fun aRoadRoundTheMessageThatShowsItIsFound() {
        val said = FairMedia(title, listOf(episode(both, branch = true))).unfair(50, 1)
        assertEquals(
            listOf("s1.e1:50 asks about film call", "s1.e1:60 asks about model box"),
            said.map {
                it.substringBefore(',')
            },
        )
        val some = said.map { it.substringAfter("and in ").substringBefore(" of 50 seasons").toInt() }
        assertTrue(some.all { it in 1..49 } && some.distinct().size == 1)
    }

    /** Whoever may pass a question by can also answer it, and then he needs the film. */
    @Test
    fun aQuestionThatMayStayOpenHasToBeFairToo() {
        fun said(branch: Boolean) = FairMedia(title, listOf(episode(both, branch, open = true))).unfair(50, 1)
        assertEquals(emptyList(), said(branch = false))
        assertEquals(1, said(branch = true).count { it.startsWith("s1.e1:50 asks about film call, and in ") })
    }

    @Test
    fun whatNobodyEverShowsIsMissedInEverySeason() {
        val said = FairMedia(title, listOf(episode(listOf(Op.Say(player, Body.Text("Nothing."))), false))).unfair(20, 1)
        assertEquals(2, said.count { "in 20 of 20 seasons it was not there yet. Show it first." in it })
    }

    /** Asks about the film, after [where], and shows nothing. */
    private fun later(
        first: LoweredEpisode,
        vararg where: Op,
    ): LoweredEpisode {
        val header = first.pack.header.copy(episode = 2, assetRefs = emptyList())
        val ops = where.toList() + Op.Ask(1) + Op.Lock("End", true)
        return LoweredEpisode(first.pack.again(header, ops), OpSourceMap(first.sources.refs.take(ops.size)))
    }

    private fun EpisodePack.again(
        header: PackHeader,
        ops: List<Op>,
    ) = EpisodePack(header, ops, interactions, pins = pins, direction = direction)

    @Test
    fun aFilmOfAnEarlierEpisodeIsStillInItsChat() {
        val first = episode(both, branch = false)
        assertEquals(emptyList(), FairMedia(title, listOf(first, later(first))).unfair(20, 1))
        assertEquals(1, FairMedia(title, listOf(later(first))).unfair(20, 1).size)
    }

    /** The first episode shows a film and asks nothing. Only when it is this film the second one may ask about it. */
    @Test
    fun aFilmNobodyAskedAboutWasSeenAllTheSameAndAnotherOneIsNoHelp() {
        val whole = episode(both, branch = false)

        fun after(name: String): Int {
            val header = whole.pack.header.copy(assetRefs = listOf(AssetRef(name, "clip", false, op = 0)))
            val table =
                FilmTable.TABLE.run {
                    mapOf(this.name to encode(FilmTable(listOf(film.copy(id = AssetId(name))))))
                }
            val quiet =
                EpisodePack(header, both + Op.Lock("End", true), pins = listOf(pin), direction = whole.pack.direction)
            val seen = quiet.withTables(emptyMap(), table)
            val first = LoweredEpisode(seen, OpSourceMap(whole.sources.refs.take(3)))
            return FairMedia(title, listOf(first, later(whole))).unfair(20, 1).size
        }
        assertEquals(0, after("call"))
        assertEquals(1, after("gate"))
    }

    @Test
    fun whoTookTheOtherRoadInTheFirstEpisodeStillLacksItInTheSecond() {
        val first = episode(both, branch = true)
        val said = FairMedia(title, listOf(first, later(first))).unfair(50, 1).map { it.substringBefore(',') }
        assertEquals(1, said.count { it == "s1.e2:10 asks about film call" })
    }

    /** Two chats, and each of them lies on a phone of its own. */
    private val chats =
        title.cast.threads
            .take(2)
            .map { it.id }
    private val phones = chats.map { Device(PhoneId(it.value.substringBefore('-') + "phone"), player, listOf(it)) }
    private val table = PhonesTable.TABLE.run { name to encode(PhonesTable(phones)) }
    private val pair = title.copy(tables = title.tables + table)
    private val enter = chats.map { Op.Enter(OpContext.InThread(it)) }

    /** The film comes on the first phone. The question is asked on [asked], after a word on the second one. */
    private fun onTwoPhones(asked: Int): List<String> {
        val shown = listOf(enter[0]) + both + enter[1] + Op.Say(player, Body.Text("Here too.")) + enter[asked]
        return FairMedia(pair, listOf(episode(shown, branch = false))).unfair(20, 1)
    }

    @Test
    fun aFilmOnTheOtherPhoneIsNotInHandAndWhatIsPinnedIs() {
        assertEquals(emptyList(), onTwoPhones(asked = 0))
        val said = onTwoPhones(asked = 1).single()
        assertTrue("asks about film call, and in 20 of 20 seasons it was not on the phone in hand." in said, said)
    }

    @Test
    fun aFilmOfAnEarlierEpisodeStaysOnThePhoneItCameOn() {
        val first = episode(listOf(enter[0]) + both, branch = false)

        fun asked(phone: Int) = FairMedia(pair, listOf(first, later(first, enter[phone]))).unfair(20, 1)
        assertEquals(emptyList(), asked(0))
        assertTrue("in 20 of 20 seasons it was not on the phone in hand." in asked(1).single())
    }

    @Test
    fun whatIsShownOrAskedOutsideEveryChatIsOnEachPhone() {
        val word = Op.Say(player, Body.Text("A word."))
        val scene = Op.Enter(OpContext.InScene)
        val shownThere = listOf(enter[0], word, scene) + both + enter[1]
        val askedThere = listOf(enter[0]) + both + enter[1] + word + scene
        for (ops in listOf(shownThere, askedThere)) {
            assertEquals(emptyList(), FairMedia(pair, listOf(episode(ops, branch = false))).unfair(20, 1))
        }
    }

    private fun parse(text: String) =
        kotlinx.serialization.json.Json
            .parseToJsonElement(text) as JsonObject
}
