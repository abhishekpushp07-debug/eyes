package studio.app.walk

import android.content.res.Configuration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import org.robolectric.RuntimeEnvironment
import studio.app.ActivityFrames
import studio.app.FrameApp
import studio.app.InterruptionApp
import studio.app.MINI_ID
import studio.app.RootState
import studio.app.SlicePlayer
import studio.app.TestPacks
import studio.app.titleLexicon
import studio.engine.save.SaveFile
import studio.engine.session.PackSource
import studio.engine.world.SeasonState
import studio.kernel.Lexicon
import studio.kernel.Outcome
import studio.kernel.TitleId
import studio.script.model.TitleManifest
import studio.script.model.Words
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.PackCodec
import studio.script.model.pack.TitlePack
import studio.sim.walk.Road
import studio.sim.walk.WalkPlan
import studio.testkit.Fixtures

/** The app with one title installed, and a disc that outlives its process. A crew names its own title in one line. */
internal abstract class WalkApp(
    val title: TitleId,
) : InterruptionApp() {
    /** The language of the words around the story. Null: as the title has them. */
    var language: String? = null

    override fun source(): PackSource = TranslatedPacks(TestPacks(listOf(title))) { language }
}

/** The same title with the phone's own words in another language. The story keeps its own. */
internal class TranslatedPacks(
    private val packs: TestPacks,
    private val language: () -> String?,
) : PackSource by packs {
    override suspend fun title(id: TitleId): Outcome<TitlePack> =
        packs.title(id).map { pack ->
            val tag = language() ?: return@map pack
            val form = TitleManifest.serializer()
            val manifest = Json.encodeToJsonElement(form, pack.manifest).jsonObject + ("locale" to JsonPrimitive(tag))
            pack.copy(manifest = Json.decodeFromJsonElement(form, JsonObject(manifest)))
        }
}

/** The title that was ordered, or the practice title. */
internal class NamedWalkApp : WalkApp(WalkOrder.given?.title ?: MINI_ID)

/** Opens the app on that title and gives a [Walk] everything it needs. */
internal class WalkStage(
    private val frames: ActivityFrames,
    private val held: HeldPhone,
    camera: WalkCamera,
) : AutoCloseable {
    private val app = (RuntimeEnvironment.getApplication() as WalkApp).also { it.language = held.language }
    val title: WalkTitle = WalkTitle(app.title)
    private val installed get() = title.pack
    val words: Lexicon = titleLexicon(installed.lexicon, Words.of(held.language ?: installed.manifest.locale))
    val player: SlicePlayer = SlicePlayer(frames)
    val finger: RobolectricGlass = RobolectricGlass(frames, player, ::leap, camera::take)
    val glass: Glass = if (held.spoken) SpokenGlass(finger, word("lock.unlock", "Unlock")) else finger

    private var ready = false

    fun season(road: Road = Road.Best): List<WalkPlan> = title.season(road)

    /**
     * One evening after the other, as a player has them: the ending, the library, and back into the title. When the first
     * is not the first of the season, the evenings before it already lie on the disc.
     */
    fun play(
        plans: List<WalkPlan>,
        hands: Hands = Hands.standard,
        atStop: List<AtStop> = emptyList(),
    ) {
        if (!ready) begin(plans.first())
        for (plan in plans) {
            walk(hands, atStop).play(plan)
            leave()
            atStop.forEach { it.end(plan) }
        }
    }

    fun walk(
        hands: Hands = Hands.standard,
        atStop: List<AtStop> = emptyList(),
    ): Walk {
        enter()
        return Walk(glass, words, hands, atStop) { player.session }
    }

    /** Into the title from wherever the app stands. A story that has begun lies on top of the library, so its card comes first. */
    fun enter() {
        catalog()
        while (player.host.state.value !is RootState.InTitle) {
            val before = player.host.detail.value
            val name = installed.manifest.name
            glass.press(glass.await("the way into the title") { button("Play") ?: button("Continue") ?: button(name) })
            player.advanceUntil("the next page") {
                player.host.state.value is RootState.InTitle ||
                    player.host.detail.value != before
            }
        }
        player.advanceUntil("the phone") { player.host.title.value != null }
    }

    private fun catalog() {
        player.advanceUntil("catalog") { player.host.startup.value != null }
        if (!ready) held.prepare(player)
        ready = true
    }

    private fun begin(plan: WalkPlan) {
        catalog()
        val save = title.savedBefore(plan)
        if (save.season.results.isNotEmpty()) write(save)
    }

    /** Somebody has never played this title, on a phone on which it was already played to the end. */
    fun startAgain() {
        catalog()
        write(SaveFile(app.title, installed.manifest.version, SeasonState()))
    }

    /** Also while no process of the app lives. */
    fun write(save: SaveFile) {
        val host = player.host
        val written =
            CoroutineScope(host.graph.dispatchers.main).async {
                checkNotNull(
                    host.graph
                        .store(app.title)
                        .save(save)
                        .getOrNull(),
                )
            }
        player.advanceUntil("the evenings before") { written.isCompleted }
    }

    /** The button at the end of an episode, and the moment until the save is closed. */
    fun leave() {
        val button = word("episode.continue", "Continue")
        glass.press(
            glass.await("the way out of the ending") {
                shown.firstOrNull { Can.PRESS in it.can && it.words.any { word -> word.endsWith(button) } }
            },
        )
        player.advanceUntil("the library") { player.host.title.value == null }
    }

    /** Android gives the running app letters of another size. */
    fun letters(scale: Float) {
        val config = Configuration(player.activity.resources.configuration).apply { fontScale = scale }
        player.owner.configurationChange(config).visible()
        player.settle()
    }

    private fun word(
        key: String,
        usual: String,
    ) = words.snapshot()[key]?.takeIf { it.isNotBlank() } ?: usual

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun leap(ms: Long) = (RuntimeEnvironment.getApplication() as FrameApp).tasks.scheduler.advanceTimeBy(ms)

    override fun close() = player.close()
}
