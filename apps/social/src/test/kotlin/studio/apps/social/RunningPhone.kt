package studio.apps.social

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.serialization.json.JsonObject
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.SessionStorage
import studio.engine.session.TitleSession
import studio.engine.social.Social
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.SeasonId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.media.video.api.VideoEngine
import studio.script.model.AppDef
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.StreamTable
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.TitleManifest
import studio.script.model.ir.AssetRef
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.PackHeader
import studio.script.model.pack.TitlePack
import studio.script.model.story.EditTable
import studio.script.model.story.FilmDef
import studio.script.model.story.FilmTable
import studio.script.model.story.SocialTable
import studio.script.model.story.StoryLine
import studio.script.model.story.StoryTable
import studio.testkit.VirtualDirector
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.SessionPhoneHost
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.PhoneNavigator
import kotlin.coroutines.ContinuationInterceptor
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext

private const val ROUNDS = 12
private const val STILL = 0f
private const val HALF = 2f
private const val STEP = 64L
private const val HOUR = 60
private const val YEAR = 2030
private const val MARCH = 3
private const val EPISODE = 1
private val day = StoryDate(YEAR, MARCH, EPISODE)
private val winter = SeasonId("winter")

/** One social app with one page and one chat: a title as small as it can be. */
internal val square = AppId("square")
internal val pond = ThreadId("pond")
internal val beam = AppId("beam")
internal val booth = ThreadId("booth")
internal val talk = ThreadId("talk")
internal val ann = Contact(ContactId("ann"), "Ann")
internal val ben = Contact(ContactId("ben"), "Ben")
internal val me = Contact(ContactId("me"), "Me", kind = ContactKind.ME)
private val people = listOf(ann, ben, me)
private val apps =
    listOf(
        AppDef(square, "social", "Square"),
        AppDef(beam, "stream", "Beam"),
        AppDef(AppId("chat"), "chat", "Chat"),
    )
private val manifest = TitleManifest(TitleId("sample"), "A", EPISODE, EPISODE, seasons = emptyList(), apps = apps)
internal val sampleTitle =
    TitlePack(
        manifest = manifest,
        cast =
            Cast(
                people,
                listOf(
                    ThreadDef(pond, "Ann", ThreadKind.APP, "Ann", square, people.map { it.id }),
                    ThreadDef(booth, "Ann", ThreadKind.APP, "Ann", beam, people.map { it.id }),
                    ThreadDef(talk, "Ann", ThreadKind.CHAT, "Ann", AppId("chat"), listOf(ann.id, me.id)),
                ),
            ),
        lexicon = emptyMap(),
        catalog = CatalogEntry.from(manifest),
        places = emptyMap(),
        assets = emptyMap(),
        release = false,
    )

internal fun say(
    from: Contact,
    text: String,
    hour: Int,
    minute: Int = 0,
) = Op.Say(from.id, Body.Text(text), at(hour, minute))

internal fun at(
    hour: Int,
    minute: Int,
) = StoryInstant(day, StoryClock(hour * HOUR + minute))

/** [row] is the place of a line in the list of operations. */
internal fun lineAt(row: Int) = StoryLine(winter, EPISODE, row)

/** The first episode plays on the first of March, the second on the day after. */
@Suppress("LongParameterList")
internal fun evening(
    vararg ops: Op,
    episode: Int = EPISODE,
    social: SocialTable = SocialTable(),
    streams: StreamTable = StreamTable(),
    edits: EditTable = EditTable(),
    films: List<FilmDef> = emptyList(),
    sheets: List<FilmDef> = films,
): EpisodePack {
    val pictured = sheets.map { AssetRef(it.stills.strip.sheet.value, "image", placeholder = false) }
    val pack =
        EpisodePack(
            PackHeader(manifest.id, winter, episode, "", day.copy(day = episode), "", assetRefs = pictured),
            ops.toList(),
        )
    val rows =
        listOf(
            SocialTable.TABLE row social,
            StreamTable.TABLE row streams,
            EditTable.TABLE row edits,
            FilmTable.TABLE row FilmTable(films),
        )
    val (pictures, tables) = rows.partition { (table) -> table.picture }
    return pack.withTables(tables.packed(), pictures.packed())
}

private infix fun <T : Any> StoryTable<T>.row(value: T) = this to encode(value)

private fun List<Pair<StoryTable<*>, JsonObject>>.packed() = associate { (table, value) -> table.name to value }

/** The mounted app in front of a running session, in the virtual time of both. */
internal class RunningPhone(
    val time: VirtualDirector<TitleSession, SessionState>,
    val screen: SocialHost,
    private val turn: (ThreadId?, Long?) -> Unit,
) {
    val frame get() = time.director.state.value
    var recreate: () -> Unit = {}

    /** The phone is turned: the app is built anew from what was written down. */
    fun rotate() {
        recreate()
        settle()
    }

    fun settle() =
        repeat(ROUNDS) {
            time.advanceUntilIdle()
            screen.advance(STEP)
        }

    fun turnTo(context: OpContext?) {
        time.director.intent(Intent.Focus(context))
        settle()
    }

    fun follow(
        thread: ThreadId?,
        at: Int?,
    ) {
        turn(thread, at?.toLong())
        settle()
    }

    fun touch(words: String) {
        screen.press(screen.said().first { words in it })
        settle()
    }

    fun sees(words: String) = screen.said().any { words in it }

    /** Draws the page up until [words] stand on it, or the other way. */
    fun lookDownTo(
        words: String,
        down: Boolean = true,
    ) {
        repeat(ROUNDS) {
            if (sees(words)) return
            val list = screen.nodes().first { SemanticsProperties.VerticalScrollAxisRange in it.config }
            val step = list.size.height / if (down) HALF else -HALF
            check(checkNotNull(list.config[SemanticsActions.ScrollBy].action)(STILL, step))
            settle()
        }
    }

    /** Where a revealed line stands in the running episode. */
    fun row(words: String): Int {
        val feed = Social.feed(frame, square)
        val things = feed.entries.filterIsInstance<Social.PostView>() + feed.stories
        return things
            .flatMap { it.comments + it }
            .first { it.words() == words }
            .line.place.seq
    }
}

internal fun Social.Thing.words() = (line.body as? Body.Text)?.text

@Suppress("LongParameterList")
internal fun played(
    pack: EpisodePack,
    app: AppId = square,
    pace: Pace = Pace.FAST,
    video: VideoEngine? = null,
    still: Boolean = false,
    background: CoroutineContext = EmptyCoroutineContext,
    next: NextDay? = null,
    check: RunningPhone.() -> Unit,
) = running(pack, pace, next) { time ->
    val session = time.director
    time.advanceUntilIdle()
    val plugin =
        if (app == beam) streamApp(sampleTitle, session) else socialApp(sampleTitle, session, video, background)
    var route by mutableStateOf(AppRoute(app))
    var pages by mutableStateOf<SaveableStateRegistry?>(SaveableStateRegistry(null) { true })
    onScreen({
        val state by session.state.collectAsState()
        // The phone mounts its apps anew for the next episode.
        val run = state.playback.takeIf { next != null }
        CompositionLocalProvider(LocalSaveableStateRegistry provides (pages ?: return@onScreen)) {
            key(run) {
                val host = remember { SessionPhoneHost(session, sampleTitle, Nowhere, Unit) {} }
                StudioTheme(reduceMotion = still) { plugin.Screen(route, host) }
            }
        }
    }) {
        val phone = RunningPhone(time, this) { thread, at -> route = AppRoute(app, thread, at) }
        phone.recreate = {
            val written = pages?.performSave()
            pages = null
            phone.settle()
            pages = SaveableStateRegistry(written) { true }
        }
        phone.check()
    }
}

/** What is played after this evening, and where the phone writes down what was played. */
internal class NextDay(
    val pack: EpisodePack,
    val storage: (CoroutineDispatcher) -> SessionStorage,
)

/** The story alone, unlocked. Nothing has been told yet. */
internal fun running(
    pack: EpisodePack,
    pace: Pace,
    next: NextDay? = null,
    check: (VirtualDirector<TitleSession, SessionState>) -> Unit,
) {
    val time =
        VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(
                    scope,
                    sampleTitle,
                    pack,
                    clock,
                    dispatcher = dispatcher,
                    episodes = { if (it == EPISODE) pack else next?.pack },
                    storage = next?.storage?.invoke(dispatcher),
                )
            },
            { it.state },
        )
    time.use {
        it.director.intent(Intent.SetPace(pace))
        it.director.intent(Intent.Unlock())
        check(it)
    }
}

internal object Nowhere : PhoneNavigator<AppRoute, SurfaceRequest> {
    override fun open(
        app: AppId,
        route: AppRoute,
    ) = error("Unexpected app")

    override fun push(route: AppRoute) = error("Unexpected page")

    override fun back() = error("Unexpected back")

    override fun home() = error("Unexpected home")

    override fun showSurface(request: SurfaceRequest) = error("Unexpected surface")
}
