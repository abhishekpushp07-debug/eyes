package studio.app

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.PackSource
import studio.engine.world.EpisodeKey
import studio.kernel.AppId
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.EngineApi
import studio.kernel.EpisodeId
import studio.kernel.Outcome
import studio.kernel.PinId
import studio.kernel.SeasonId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.model.AttentionMode
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.EpisodeRef
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.script.model.SeasonDef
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
import studio.script.model.ir.GrantMode
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.PinDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.pack.TitlePack
import java.io.InputStream
import kotlin.test.Test
import kotlin.test.assertFalse

/** What was taken from a page leads to that page, on the phone that the player holds. */
@RunWith(RobolectricTestRunner::class)
@Config(
    shadows = [SliceAudio::class],
    sdk = [Config.NEWEST_SDK],
    application = PinFileApp::class,
    qualifiers = "w412dp-h915dp-mdpi",
)
internal class PinFileTest {
    @get:Rule val frames = ActivityFrames()

    private val source = Lexicons.defaults.text(LexKeys.EVIDENCE_SOURCE)

    @Test
    fun aCardOpensThePageItWasTakenFromAndBackOpensTheCardAgain() =
        SlicePlayer(frames).use { player ->
            player.openBoard()
            player.tap("card", PageStory.TAKEN)
            assertFalse(player.shows(PageStory.LINE))
            player.tap("source", source)
            player.advanceUntil("page") { player.shows(PageStory.LINE) }
            player.back()
            player.advanceUntil("card again") { player.shows(PageStory.WHY) && player.offers(source) }
            player.back()
            player.boardAgain(PageStory.WHY)
            assertFalse(player.shows(PageStory.WHY), "a new visit begins with the board")
        }

    @Test
    fun aCardOfALineOpensTheLineAndAHiddenPageOffersNothing() =
        SlicePlayer(frames).use { player ->
            player.openBoard()
            player.tap("hidden", PageStory.HIDDEN)
            player.advanceUntil("card") { player.shows(PageStory.HIDDEN_WHY) }
            assertFalse(player.offers(source))
            player.back()
            player.boardAgain(PageStory.HIDDEN_WHY)
            player.tap("line", PageStory.SAID)
            player.tap("source", source)
            player.advanceUntil("chat") { player.state.director.focus == PageStory.chat }
            player.advanceUntil("line") { player.shows(PageStory.NOTE) }
        }

    /** The phone ended the app overnight. What he took from the page still leads to the page. */
    @Test
    fun theCardStillOpensItsPageAfterTheAppWasEnded() =
        SlicePlayer(frames).use { player ->
            player.openBoard()
            player.disturb(Disturbance.RECREATE) {}
            if (!player.offers(EVIDENCE)) player.back()
            player.boardAgain(PageStory.WHY)
            player.tap("card", PageStory.TAKEN)
            player.tap("source", source)
            player.advanceUntil("page") { player.shows(PageStory.LINE) }
            player.back()
            player.advanceUntil("card again") { player.shows(PageStory.WHY) && player.offers(source) }
        }

    /** He came back to the card and put it away. Whatever happens to the phone then, it does not come out by itself. */
    @Test
    fun aCardThatHePutAwayStaysAway() =
        SlicePlayer(frames).use { player ->
            player.openBoard()
            player.tap("card", PageStory.TAKEN)
            player.tap("source", source)
            player.advanceUntil("page") { player.shows(PageStory.LINE) }
            player.back()
            player.advanceUntil("card again") { player.shows(PageStory.WHY) }
            player.tap("put away", Lexicons.defaults.text(LexKeys.CHAT_BACK))
            player.advanceUntil("board") { player.offers(PageStory.SAID) && !player.shows(PageStory.WHY) }
            for (kind in listOf(
                Disturbance.ROTATE,
                Disturbance.THEME,
                Disturbance.BACKGROUND_HOUR,
                Disturbance.RECREATE,
            )) {
                player.disturb(kind) {}
                player.advanceUntil("$kind") { player.offers(PageStory.SAID) || player.shows(PageStory.WHY) }
                assertFalse(player.shows(PageStory.WHY), "$kind: ${player.nodes().flatMap { it.labels() }}")
            }
        }

    private fun SlicePlayer.openBoard() {
        advanceUntil("catalog") { host.startup.value != null }
        tap("library", PageStory.NAME)
        tap("play", "Play")
        advanceUntil("player") { host.state.value is RootState.InTitle && host.title.value != null }
        session.intent(Intent.SetPace(Pace.INSTANT))
        session.intent(Intent.Unlock())
        advanceUntil("question") { state.interaction != null }
        tap("evidence", EVIDENCE)
        advanceUntil("board") { offers(PageStory.SAID) }
    }

    /** Home first: a page that is still closing keeps its card. */
    private fun SlicePlayer.boardAgain(card: String) {
        advanceUntil("home") { offers(EVIDENCE) && !shows(card) }
        tap("evidence", EVIDENCE)
        advanceUntil("board") { offers(PageStory.SAID) }
    }

    private fun SlicePlayer.back() {
        activity.onBackPressedDispatcher.onBackPressed()
        settle()
    }

    private fun SlicePlayer.shows(text: String) = nodes().any { node -> node.labels().any { text in it } }

    private fun SlicePlayer.offers(label: String) = nodes().any { label in it.labels() && it.action() != null }

    private companion object {
        const val EVIDENCE = "Evidence"
    }
}

internal class PinFileApp : InterruptionApp() {
    override fun source(): PackSource = PageStory
}

/** Three cards: of a line, of a page on this phone, and of a page that nobody has shown yet. */
private object PageStory : PackSource {
    const val NAME = "Station"
    const val NOTE = "The page is in the box."
    const val LINE = "One parcel out."
    const val SAID = "What Jo said"
    const val TAKEN = "The torn page"
    const val WHY = "It was in the box."
    const val HIDDEN = "The other page"
    const val HIDDEN_WHY = "Nobody has it yet."
    val chat = OpContext.InThread(ThreadId("direct"))
    private const val ZERO = 0
    private const val ONE = 1
    private const val YEAR = 2028
    private const val NOON = 720
    private const val FIRST_PIN = 2
    private val id = TitleId("station")
    private val season = SeasonId("s1")
    private val date = StoryDate(YEAR, ONE, ONE)
    private val jo = Contact(ContactId("jo"), "Jo")
    private val cards = listOf("line" to (SAID to NOTE), "page" to (TAKEN to WHY), "other" to (HIDDEN to HIDDEN_WHY))
    private val pins = cards.map { (key, card) -> PinDef(PinId(key), card.first, card.second) }

    private val title: TitlePack by lazy {
        val seasons = listOf(SeasonDef(season, NAME, listOf(EpisodeRef(EpisodeId("e1"), ONE, "one.story"))))
        val manifest =
            TitleManifest(id, NAME, ONE, EngineApi.CURRENT, seasons = seasons, attention = AttentionMode.FREE)
        val people = listOf(Contact(ContactId("me"), "Me", kind = ContactKind.ME), jo)
        val thread = ThreadDef(chat.id, jo.name, ThreadKind.CHAT, jo.name, AppId("chat"), people.map { it.id })
        val files =
            FileDirectory(
                listOf(FileFolder("box", "Box")),
                listOf(
                    file("page", FileVisibility.Always),
                    file("other", FileVisibility.Granted(PinId("never"), season)),
                ),
            )
        TitlePack(
            manifest,
            Cast(people, listOf(thread)),
            emptyMap(),
            CatalogEntry.from(manifest),
            emptyMap(),
            emptyMap(),
            false,
        ).copy(files = files)
    }

    private fun file(
        key: String,
        visible: FileVisibility,
    ): FileDef {
        val document = FileContent.Document(key, FileOrigin(season, ONE), ONE)
        return FileDef(AssetId(key), FileDetails("box", key, date), document, visible)
    }

    private fun source(told: String): JsonObject = buildJsonObject { put("source", told) }

    private val episode: EpisodePack by lazy {
        val line = Op.Say(jo.id, Body.Text(NOTE), StoryInstant(date, StoryClock(NOON)))
        val ask = InteractionDef(Presentation.REPLY, null, Resolution.COMMIT, "Wait", null, listOf(OptionDef("OK")))
        val ops =
            listOf(Op.Enter(chat), line) + pins.map { Op.Grant(it.id, GrantMode.AUTO) } +
                listOf(Op.Ask(ZERO), Op.Lock("End", true))
        val page =
            buildJsonObject {
                put("template", "plain")
                putJsonArray("pages") { add(LINE) }
            }
        val told = listOf("message(direct, 12:00, \"$NOTE\")", "file(page)", "file(other)")
        val direction = told.withIndex().associate { (index, text) -> "pin.${FIRST_PIN + index}" to source(text) }
        val header = PackHeader(id, season, ONE, NAME, date, "")
        EpisodePack(header, ops, listOf(ask), pins = pins, direction = direction + ("doc.page" to page))
    }

    override suspend fun titles(): List<TitleId> = listOf(id)

    override suspend fun title(id: TitleId): Outcome<TitlePack> = Outcome.Ok(title)

    override suspend fun episode(key: EpisodeKey): Outcome<EpisodePack> = Outcome.Ok(episode)

    override fun openAsset(
        title: TitleId,
        asset: AssetId,
    ): Outcome<InputStream> = unavailable()
}
