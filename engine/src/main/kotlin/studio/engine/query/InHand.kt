package studio.engine.query

import kotlinx.collections.immutable.PersistentMap
import studio.engine.bench.broughtFiles
import studio.engine.director.RevealedWorld
import studio.engine.edit.onScreen
import studio.engine.files.FileTimeline
import studio.engine.phone.shelved
import studio.engine.phone.shutDoors
import studio.engine.social.Social
import studio.engine.social.standsOnPage
import studio.engine.vm.Step
import studio.engine.vm.StoryRows
import studio.engine.vm.Vm
import studio.engine.vm.candidates
import studio.engine.vm.messageSequences
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.AssetId
import studio.kernel.PinId
import studio.kernel.ThreadId
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.CommentTarget
import studio.script.model.ir.DetailTarget
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileVisibility
import studio.script.model.ir.Grounds
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.PostTarget
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.ir.parts
import studio.script.model.pack.TitlePack
import studio.script.model.story.EditTable
import studio.script.model.story.LockDef.Door
import studio.script.model.story.Photo
import studio.script.model.story.PhotoTable
import studio.script.model.story.SocialTable
import studio.script.model.story.names

/**
 * What the player has in hand when everything up to here has come to him. A robot has no screen, so it asks here and hears
 * what the phone would say: the same timeline of files with the same doors, and a message or a post only while it stands there.
 */
@Suppress("LongParameterList") // One moment of one evening, made in two places of this file.
internal class InHand private constructor(
    private val title: TitlePack,
    private val packs: List<EpisodePack>,
    private val timeline: FileTimeline,
    private val story: StoryRows,
    private val world: World,
    /** The evenings of this season before this one, each at its end, as the pages of a feed have them. */
    private val past: Social.Past,
) : Vm.Hand {
    /** At the first moment of an evening. What he had open when [before] ended is open still, as long as the season lasts. */
    constructor(
        title: TitlePack,
        pack: EpisodePack,
        start: World,
        before: InHand? = null,
    ) : this(
        title,
        before?.packs.orEmpty() + pack,
        FileTimeline(title).keeping(kept(start, before)),
        StoryRows.EMPTY,
        start,
        past(start, before),
    )

    /** The evenings of the season so far. The last one is tonight's. */
    private val pack = packs.last()
    private val earlier by lazy { packs.dropLast(TONIGHT) }

    private val view by lazy { RevealedWorld(world, world.seq, pack, story) }
    private val shut by lazy { world.shutDoors(pack) }
    private val files by lazy { timeline.at(world.seq, shut) }

    override fun after(step: Step): InHand {
        // Only a changed message, a photo and a post ask which line of the script brought a row.
        val asked = listOf(EditTable.TABLE, PhotoTable.TABLE, SocialTable.TABLE).any { it.of(pack) != null }
        val rows = if (asked) StoryRows.Builder(story).record(step).build() else story
        return InHand(title, packs, timeline.record(step), rows, step.world, past)
    }

    override fun sequence(message: Target.Message): Int? = readable(message).firstOrNull()?.seq

    override fun sequences(messages: List<Target.Message>): PersistentMap<Target, Int> =
        messageSequences(messages, ::readable)

    override fun holds(
        target: Target,
        offered: Set<PinId>,
    ): Boolean =
        when (target) {
            is Target.Message -> sequence(target) != null
            is Target.Pin -> target.id in world.inventory.pins || target.id in offered
            is PostTarget -> view.standsOnPage(target.id, past)
            is CommentTarget -> view.standsOnPage(target.id, past)
            is SetOf -> target.items.count { holds(it, offered) } >= target.enough
            is Grounds -> target.legs.all { holds(it, offered) }
            else -> kept(target, offered) ?: target.parts().all { holds(it, offered) }
        }

    /** What lies in a file or is a picture. Null for everything else. */
    private fun kept(
        target: Target,
        offered: Set<PinId>,
    ): Boolean? =
        when (target) {
            is Target.File -> opens(target.id, offered)
            is Target.Line -> opens(target.file, offered)
            is LogRowTarget -> opens(target.file, offered)
            is Target.Hotspot -> shows(target.asset)
            is DetailTarget -> shows(target.asset)
            else -> null
        }

    private fun readable(message: Target.Message): List<Item> =
        world.candidates(message).filter { shows(message.thread, it) }

    private fun shows(
        thread: ThreadId,
        line: Item,
    ): Boolean {
        // What was said in a call is gone from the screen. He can have kept it while it was spoken.
        if (world.cast.threads.any { it.id == thread && it.kind == ThreadKind.CALL }) return true
        val row = view.onScreen(OpContext.InThread(thread), line.seq) ?: return false
        return row.seq >= FIRST_ARGUMENT_ROW || files.fragment(world.cast, thread, row) != null
    }

    private fun opens(
        file: AssetId,
        offered: Set<PinId>,
    ): Boolean {
        val papers =
            title.files
                ?.files
                .orEmpty()
                .filter { it.id == file }
        val near = papers.any { (it.visibleFrom as? FileVisibility.Granted)?.pin in offered }
        return near || papers.isEmpty() || files.has(file)
    }

    /**
     * A picture that no message, no file and no gallery brings belongs to a room, to a film or to the question itself.
     * One that an earlier evening brought does so only where this evening names it: its gallery is another one.
     */
    private fun shows(picture: AssetId): Boolean {
        val papers = papersWith(picture)
        val shown =
            papers.any { files.has(it.id) } || picture in view.broughtFiles() || lies(picture) ||
                view.chatPictures(world.threads.keys).any { it.asset == picture }
        val brought = papers.isNotEmpty() || pack.hangs(picture) || pack.sends(picture)
        return shown || (!brought && (pack.names(picture) || earlier.none { it.hangs(picture) || it.shows(picture) }))
    }

    private fun papersWith(picture: AssetId) =
        title.files
            ?.files
            .orEmpty()
            .filter { it.id == picture || (it.source as? FileContent.Image)?.id == picture }

    /** In the gallery of a phone that is open, in an album that is open, and the phone has not forgotten it. */
    private fun lies(picture: AssetId): Boolean =
        view.shelved { it.asset == picture && it.isOpen() }.any { it.shelf != PhotoTable.Shelf.Gone }

    private fun Photo.isOpen() = Door.Phone(phone) !in shut && album?.let { Door.Album(it) in shut } != true

    private fun EpisodePack.hangs(picture: AssetId): Boolean =
        PhotoTable.TABLE
            .of(this)
            ?.photos
            .orEmpty()
            .any { it.asset == picture }

    private fun EpisodePack.shows(picture: AssetId): Boolean =
        pictures().values.any { art -> art.any { it.id == picture.value } }

    private fun EpisodePack.sends(picture: AssetId): Boolean {
        val named = header.assetRefs.filter { it.id == picture.value }.mapNotNull { it.op }
        return ops.withIndex().any { (pc, op) ->
            val body = (op as? Op.Say)?.body as? Body.Media
            body != null && (picture in body.assets || pc in named)
        }
    }

    private companion object {
        const val TONIGHT = 1

        fun past(
            start: World,
            before: InHand?,
        ): Social.Past {
            val evenings = before?.run { past.episodes + view }.orEmpty()
            return Social.Past(evenings.filter { it.raw.episode.season == start.episode.season })
        }

        fun kept(
            start: World,
            before: InHand?,
        ): Set<FileVisibility> {
            val season = start.episode.season
            val lines =
                before
                    ?.timeline
                    ?.at(Int.MAX_VALUE)
                    ?.opened
                    .orEmpty()
                    .filter { it is FileVisibility.AtAnchor && it.origin.season == season }
            return start.inventory.pins.keys
                .mapTo(mutableSetOf()) { FileVisibility.Granted(it, season) } + lines
        }
    }
}
