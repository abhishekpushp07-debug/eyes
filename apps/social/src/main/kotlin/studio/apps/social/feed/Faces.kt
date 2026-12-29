package studio.apps.social.feed

import kotlinx.collections.immutable.toPersistentList
import studio.apps.social.story.StoryCard
import studio.apps.social.story.StoryFace
import studio.apps.social.story.StoryLife
import studio.engine.social.Social
import studio.engine.world.Item
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.Lexicon
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.model.Cast
import studio.script.model.LexKeys
import studio.script.model.ir.AssetRef
import studio.script.model.ir.Body
import studio.script.model.story.Reel

/** Turns what the engine knows of a feed into what the screen draws, and adds nothing: what is unknown there is empty here. */
internal class Faces(
    private val cast: Cast,
    private val lexicon: Lexicon,
    private val art: (AssetId) -> AssetRef?,
    private val event: (Item) -> String? = { null },
    private val seen: (String) -> Boolean,
) {
    fun feed(
        title: String,
        feed: Social.Feed,
    ): FeedFace {
        val today = feed.minute?.date
        val entries =
            feed.entries.mapNotNull { entry ->
                when (entry) {
                    is Social.PostView -> post(entry, today)
                    is Social.Note -> note(entry, today)
                }
            }
        return FeedFace(title, entries.toPersistentList(), feed.stories.map(::card).toPersistentList())
    }

    /** [event] has the words of a system line, as the chats have them. One that is silent there is silent here. */
    private fun note(
        note: Social.Note,
        today: StoryDate?,
    ): NoteFace? {
        val item = note.item
        val words = if (item is Item.Narration) item.beats.joinToString(SPACE) else event(item)
        if (words.isNullOrBlank()) return null
        val id = with(note.place) { "$episode/${thread.value}/$seq" }
        return NoteFace(id, Stamp(day(note.at, today), clock(note.at)), words)
    }

    fun post(
        post: Social.PostView,
        today: StoryDate?,
    ): PostFace {
        val line = post.line
        val standing = post.comments.count { it.line.change?.gone != true }
        val change =
            line.change?.let {
                Change(
                    clock(it.at),
                    if (it.at?.date ==
                        line.at?.date
                    ) {
                        ""
                    } else {
                        day(it.at, today)
                    },
                )
            }
        val gone = line.change?.gone == true
        val print = SmallPrint(post.likes, standing, change.takeUnless { gone }, change.takeIf { gone }, line.kept)
        return PostFace(
            post.id,
            Stamp(day(line.at, today), clock(line.at)),
            person(line.from),
            said(line.body, post.reel),
            print,
        )
    }

    /** [take] tells whether the player can keep it, or give it back, at this minute. */
    fun story(
        story: Social.StoryView,
        take: Boolean,
    ): StoryFace {
        val by = Signed(person(story.line.from), clock(story.line.at))
        val watched = story.watchers.map { Signed(person(it.who), clock(it.at)) }
        return StoryFace(story.id, by, life(story), story.line.body?.let { said(it) }, watched.toPersistentList(), take)
    }

    private fun life(story: Social.StoryView) =
        StoryLife(story.left, story.life, clock(story.endsAt), seen(story.id), story.line.kept)

    fun person(id: ContactId): Person {
        val contact = cast.contacts.find { it.id == id }
        return Person(id.value, contact?.name ?: id.value, contact?.avatar)
    }

    private fun said(
        body: Body?,
        of: Reel? = null,
    ): Said {
        val media = body as? Body.Media
        val reel = of.takeIf { body != null }
        val picture =
            when {
                reel != null -> picture(reel.poster, reel.words)
                else -> media?.assets?.firstOrNull()?.let { picture(it, "") }
            }
        val length = media?.seconds?.let(::length) ?: reel?.let { "" }
        return Said(body.words(), picture, length)
    }

    private fun card(story: Social.StoryView): StoryCard {
        val line = story.line
        val picture = (line.body as? Body.Media)?.assets?.firstOrNull()
        return StoryCard(story.id, person(line.from).name, life(story), picture, line.body.words())
    }

    private fun picture(
        id: AssetId,
        words: String,
    ): Picture {
        val ref = art(id)
        val (wide, high) =
            ref
                ?.aspect
                .orEmpty()
                .split(':')
                .mapNotNull(String::toFloatOrNull)
                .takeIf { it.size == PAIR }
                ?: square
        return Picture(id, wide / high, words.ifEmpty { ref?.picture?.alt.orEmpty() })
    }

    private fun day(
        at: StoryInstant?,
        today: StoryDate?,
    ): String =
        when (at?.date) {
            null -> ""

            today -> lexicon.text(LexKeys.CHAT_TODAY)

            today?.let {
                (
                    StoryInstant(
                        it,
                        StoryClock(MIDNIGHT),
                    ) + BEFORE
                ).date
            },
            -> lexicon.text(LexKeys.CHAT_YESTERDAY)

            else -> at.date.format()
        }

    private fun clock(at: StoryInstant?): String = at?.clock?.format().orEmpty()

    private fun Body?.words(): String =
        when (this) {
            is Body.Text -> text
            is Body.Media -> caption
            is Body.Forward -> what
            is Body.Doc -> name
            null -> ""
        }

    private fun length(seconds: Int): String =
        "${seconds / MINUTE}:${(seconds % MINUTE).toString().padStart(PAIR, '0')}"

    private companion object {
        val square = listOf(SAME, SAME)
        const val SAME = 1f
        const val SPACE = " "
        const val PAIR = 2
        const val MINUTE = 60
        const val MIDNIGHT = 0
        const val BEFORE = -1L
    }
}
