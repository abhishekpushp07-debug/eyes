package studio.apps.social

import kotlinx.collections.immutable.toPersistentList
import studio.apps.social.comments.CommentFace
import studio.apps.social.comments.PostPage
import studio.apps.social.comments.Take
import studio.apps.social.feed.Faces
import studio.apps.social.feed.Signed
import studio.apps.social.feed.SmallPrint
import studio.apps.social.find.Found
import studio.apps.social.find.FoundFace
import studio.apps.social.profile.About
import studio.apps.social.profile.DatedPost
import studio.apps.social.profile.KeptFace
import studio.apps.social.profile.PersonPage
import studio.apps.social.story.StoryFace
import studio.engine.social.Social
import studio.engine.world.PlayerPin
import studio.kernel.ContactId
import studio.kernel.StoryInstant

private const val NAME = "/"

/**
 * The pages behind the feed. The feed has the words of now. What somebody said before he changed it or took it down
 * stands here only where the player has it. [can] tells whether a touch on "keep" would do anything at this minute.
 */
internal class PageFaces(
    private val faces: Faces,
    private val feed: Social.Feed,
    private val can: (Social.Line) -> Boolean,
) {
    private val today = feed.minute?.date
    private val posts = feed.entries.filterIsInstance<Social.PostView>()
    private val shelf = feed.kept.groupBy { it.id }
    private val pins = feed.kept.map { it.line.keep }.toSet()
    private val now = (posts + feed.stories).flatMap { it.comments + it }.associateBy { it.id }

    // Both the standing one and the one he kept may carry the comment. Whoever still has comments has a page, and it is the same.
    private val hosts =
        (feed.kept + posts + feed.stories).flatMap { on -> on.comments.map { it.line.place to on } }.toMap()

    /** What a touch on "keep" means under this id: the words of now, or the last ones he has of what is gone. */
    fun line(id: String): Social.Line? {
        val line = now[id]?.line
        return line?.takeIf { it.body != null } ?: shelf[id]?.last()?.line ?: line
    }

    fun post(id: String): PostPage? {
        val post = now[id] as? Social.PostView ?: shelf[id]?.last() as? Social.PostView ?: return null
        val face = faces.post(post, today)
        val said = faces.said(line(id)?.body, post.reel)
        val comments = post.comments.map { comment(it, post.line.at) }.toPersistentList()
        return PostPage(face.copy(said = said, print = here(id, face.print)), comments, take(id))
    }

    fun person(
        who: ContactId,
        account: Social.AccountView?,
    ): PersonPage {
        val own = posts.filter { it.line.from == who }
        val person = faces.person(who)
        val known = person.copy(face = account?.picture ?: person.face)
        val standing = own.count { it.line.body != null }
        val kept = feed.kept.filter { it.line.from == who }
        return PersonPage(
            About(known, account?.about.orEmpty(), standing, account?.followers),
            own.map { DatedPost(faces.post(it, today), it.line.at?.date) }.toPersistentList(),
            kept.map(::kept).toPersistentList(),
        )
    }

    /** Beside a story of the strip stand those of the strip. Beside one that only he still has stand the others he has. */
    fun stories(first: String): List<Social.StoryView> {
        if (feed.stories.any { it.id == first }) return feed.stories
        return (feed.kept.filterIsInstance<Social.StoryView>() + feed.stories).distinctBy { it.id }
    }

    fun story(view: Social.StoryView): StoryFace {
        val comments = view.comments.map { comment(it, view.line.at) }
        return faces.story(view, can(view.line), feed.minute).copy(comments = comments.toPersistentList())
    }

    /** Those that stand now. Beside one that only he still has stand the others he has. */
    fun reels(first: String): List<Social.PostView> {
        val standing = posts.filter { it.moves() }
        if (standing.any { it.id == first }) return standing
        return (feed.kept.filterIsInstance<Social.PostView>().filter { it.moves() } + standing).distinctBy { it.id }
    }

    /** A post that moves fills the page. Every other one opens with what people wrote. */
    fun open(id: String): Place = Place(if (reels(id).any { it.id == id }) Kind.REEL else Kind.POST, id)

    private fun Social.PostView.moves() = reel != null && line.body != null

    /** Where a thing of the shelf, or of a search, can be seen again. */
    fun leads(key: String): Place? =
        (feed.kept + posts + feed.stories).flatMap { it.comments + it }.find { it.key() == key }?.let(::leads)

    private fun leads(thing: Social.Thing): Place? =
        place(thing) ?: at(thing.line.place) ?: hosts[thing.line.place]?.let(::place)

    fun found(thing: Social.Thing): FoundFace {
        val line = thing.line
        val host = hosts[line.place]
        val what =
            when (thing) {
                is Social.PostView -> Found.POST
                is Social.StoryView -> Found.STORY
                is Social.CommentView -> Found.COMMENT
            }
        return FoundFace(
            thing.key(),
            faces.stamp(line, today),
            faces.person(line.from),
            faces.said(line.body, (thing as? Social.PostView)?.reel),
            what,
            to = host?.let { faces.person(it.line.from).name }.orEmpty(),
            kept = line.keep in pins,
            leads = what != Found.COMMENT || host != null,
        )
    }

    /** Where one line is shown. A comment stands under its post, and what is over has no page. */
    fun at(line: PlayerPin): Place? {
        val thing = feed.at(line) ?: return null
        val said = thing.line.place != feed.first(line)
        return if (said && thing is Social.PostView) Place(Kind.POST, thing.id) else place(thing)
    }

    private fun place(thing: Social.Thing): Place? =
        when (thing) {
            is Social.PostView -> open(thing.id)
            is Social.StoryView -> Place(Kind.STORY, thing.id).takeIf { thing.line.body != null }
            is Social.CommentView -> null
        }

    private fun comment(
        view: Social.CommentView,
        host: StoryInstant?,
    ): CommentFace {
        val by = faces.signed(view.line.from, view.line.at, host, today)
        val words = faces.said(line(view.id)?.body).words
        return CommentFace(view.id, by, words, here(view.id, faces.print(view.line, today)), take(view.id))
    }

    /** "Kept" stands under the words he has. When these are the words before, it stands there. */
    private fun here(
        id: String,
        print: SmallPrint,
    ): SmallPrint {
        val line = line(id) ?: return print
        val before = shelf[id].orEmpty().lastOrNull { it.line.keep != line.keep }
        val words = before?.let { faces.said(it.line.body).words }.orEmpty()
        return print.copy(edited = print.edited?.copy(before = words), kept = line.keep in pins)
    }

    private fun take(id: String): Take? {
        val line = line(id)?.takeIf { it.body != null && can(it) } ?: return null
        return if (line.keep in pins) Take.GIVE_BACK else Take.KEEP
    }

    /** An edit is only news on the shelf when it came after he took it. */
    private fun kept(thing: Social.Thing): KeptFace {
        val print = faces.print(thing.line, today)
        val same = now[thing.id]?.line?.keep == thing.line.keep
        val said = faces.said(thing.line.body, (thing as? Social.PostView)?.reel)
        val since = print.copy(edited = print.edited.takeUnless { same }, kept = true)
        return KeptFace(thing.key(), said, since, leads(thing) != null)
    }
}

/** He may have the same thing twice, in two wordings. */
private fun Social.Thing.key() = with(line.keep) { "$episode$NAME$seq$NAME$id" }
