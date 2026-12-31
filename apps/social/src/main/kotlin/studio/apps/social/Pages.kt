package studio.apps.social

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import kotlinx.collections.immutable.toPersistentList
import kotlinx.collections.immutable.toPersistentSet
import kotlinx.coroutines.withContext
import studio.apps.social.comments.PostActs
import studio.apps.social.comments.PostScreen
import studio.apps.social.feed.Faces
import studio.apps.social.feed.FeedActs
import studio.apps.social.feed.FeedScreen
import studio.apps.social.find.FindAt
import studio.apps.social.find.FindFace
import studio.apps.social.profile.PersonActs
import studio.apps.social.profile.ProfileScreen
import studio.apps.social.reel.ReelActs
import studio.apps.social.reel.ReelFace
import studio.apps.social.reel.ReelPlace
import studio.apps.social.reel.ReelScreen
import studio.apps.social.story.StoryActs
import studio.apps.social.story.StoryScreen
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.social.Social
import studio.engine.world.PlayerPin
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.media.video.api.VideoEngine
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.SessionPhoneHost
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext

private const val FEED = "feed"

/** What draws the pictures, the one player of the phone, without which a reel goes by its stills, and where a search may take its time. */
@Immutable
internal class Show(
    val picture: PictureSlot,
    val video: VideoEngine? = null,
    val background: CoroutineContext = EmptyCoroutineContext,
)

/** Everything the pages of one minute of the story are drawn from. */
@Stable
internal class Desk(
    val host: SessionPhoneHost<*, *, *>,
    val frame: SessionState,
    val route: AppRoute,
    val past: Social.Past,
    val show: Show,
) {
    val feed = Social.feed(frame, route.app, past)
    val faces =
        Faces(
            host.title.cast,
            host.lex,
            ::art,
            { Social.words(frame, it) },
            frame.viewState.player.watched::contains,
        )
    val pages = PageFaces(faces, feed) { Social.keep(frame, it) != null }

    private val search by lazy { Social.search(frame, feed) }

    /** Away from the screen: a letter brings up to everything that was ever posted. */
    suspend fun find(typed: String): FindFace =
        withContext(show.background) {
            val found = if (typed.isBlank()) null else search.find(typed).map(pages::found).toPersistentList()
            FindFace(typed, found)
        }

    /** What a link names, if the story has come so far. Everything else leads to the feed. */
    fun link(): Place? {
        val thread = route.thread ?: return null
        val line = route.at?.toInt() ?: return null
        val place = pages.at(PlayerPin(thread, line, frame.episode.episode))
        return if (place?.kind == Kind.REEL) place.copy(frame = reel(place.id)?.kept?.maxOrNull()) else place
    }

    private fun art(id: AssetId) = Social.picture(frame, past, id)

    private fun reel(id: String): ReelFace? = pages.reels(id).find { it.id == id }?.let(::reel)

    /** Without the sheet of its stills no hand could go through it, so then it is a poster with its words. */
    fun reel(view: Social.PostView): ReelFace {
        val film = view.reel?.let { Social.film(frame, past, it.clip) }?.takeIf { art(it.stills.strip.sheet) != null }
        val room = film?.let { Social.keep(frame, view, it.size.frames) } != null
        val kept = Social.frames(frame, view.line).toPersistentSet()
        return ReelFace(faces.post(view, feed.minute?.date), film, room, kept, faces.moment(view.line.at, feed.minute))
    }

    fun keep(
        view: Social.PostView,
        at: Int,
    ) {
        Social.keep(frame, view, at)?.let { host.intent(Intent.Play(it)) }
    }

    fun keep(line: Social.Line?) {
        line?.let { Social.keep(frame, it) }?.let { host.intent(Intent.Play(it)) }
    }
}

/** The feed, and what the player has laid over it. Each page is found again as it was left. */
@Composable
internal fun Pages(desk: Desk) {
    val way = rememberSaveable(saver = Way.Keeper) { Way(listOfNotNull(desk.link())) }
    val left = rememberSaveableStateHolder()
    var story by remember { mutableStateOf<String?>(null) }
    val found = remember { mutableStateOf(FindFace()) }
    val here = way.here
    val leave = {
        here?.let { left.removeState(it.key) }
        way.back()
    }
    left.SaveableStateProvider(here?.key ?: FEED) {
        when (here?.kind) {
            null -> FeedAt(desk, story, way) { story = null }
            Kind.POST -> PostAt(desk, here.id, way, leave)
            Kind.PERSON -> PersonAt(desk, here.id, way, leave)
            Kind.STORY -> StoryAt(desk, here.id, { story = it }, leave)
            Kind.REEL -> ReelAt(desk, here, way, leave)
            Kind.SEARCH -> FindAt(desk, way, found, leave)
        }
    }
}

@Composable
private fun FeedAt(
    desk: Desk,
    story: String?,
    way: Way,
    returned: () -> Unit,
) {
    val face = remember(desk) { desk.faces.feed(desk.host.appName(desk.route.app), desk.feed) }
    val acts =
        remember(desk, way) {
            FeedActs(
                open = { way.go(desk.pages.open(it)) },
                page = { way.go(Place(Kind.PERSON, it)) },
                story = { way.go(Place(Kind.STORY, it)) },
                search = { way.go(Place(Kind.SEARCH, "")) },
                returned = returned,
            )
        }
    FeedScreen(face.copy(back = story), acts, desk.show.picture)
}

@Composable
private fun PostAt(
    desk: Desk,
    id: String,
    way: Way,
    leave: () -> Unit,
) {
    val page = remember(desk, id) { desk.pages.post(id) }
    if (page == null) {
        LaunchedEffect(id) { leave() }
        return
    }
    val acts = PostActs({ desk.keep(desk.pages.line(it)) }, { way.go(Place(Kind.PERSON, it)) }, leave)
    PostScreen(page, acts, desk.show.picture)
}

@Composable
private fun PersonAt(
    desk: Desk,
    id: String,
    way: Way,
    leave: () -> Unit,
) {
    val page =
        remember(desk, id) {
            val who = ContactId(id)
            desk.pages.person(who, Social.account(desk.frame, desk.route.app, desk.past, who))
        }
    val acts = PersonActs({ way.go(desk.pages.open(it)) }, { desk.pages.leads(it)?.let(way::go) }, leave)
    ProfileScreen(page, acts, desk.show.picture)
}

@Composable
private fun ReelAt(
    desk: Desk,
    here: Place,
    way: Way,
    leave: () -> Unit,
) {
    val views = remember(desk, here) { desk.pages.reels(here.id) }
    val known = remember(here, desk.frame.playback) { views.any { it.id == here.id } }
    if (!known) {
        LaunchedEffect(here) { leave() }
        return
    }
    val reels = remember(desk, views) { views.map(desk::reel).toPersistentList() }
    val acts =
        ReelActs(
            open = { id, frame -> way.go(Place(Kind.POST, id), Place(Kind.REEL, id, frame)) },
            keep = { id, frame -> views.find { it.id == id }?.let { desk.keep(it, frame) } },
            leave = leave,
        )
    key(desk.frame.playback) { ReelScreen(reels, ReelPlace(here.id, here.frame), acts, desk.show) }
}

@Composable
private fun StoryAt(
    desk: Desk,
    first: String,
    look: (String) -> Unit,
    leave: () -> Unit,
) {
    val stories = remember(desk, first) { desk.pages.stories(first) }
    val shown =
        remember(desk, stories) {
            stories.map(desk.pages::story).toPersistentList()
        }
    val acts =
        StoryActs(
            look = {
                look(it)
                desk.host.intent(Intent.Watch(desk.frame.playback, it))
            },
            keep = { id -> desk.keep(stories.find { it.id == id }?.line ?: desk.pages.line(id)) },
            leave = leave,
        )
    StoryScreen(shown, first, acts, desk.show.picture)
}
