package studio.sim

import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.kernel.AssetId
import studio.kernel.Fold
import studio.kernel.PinId
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.CommentTarget
import studio.script.model.ir.DetailTarget
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileOrigin
import studio.script.model.ir.FileVisibility
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Op
import studio.script.model.ir.PostTarget
import studio.script.model.ir.Target
import studio.script.model.story.Comment
import studio.script.model.story.EditTable
import studio.script.model.story.LockDef.Door
import studio.script.model.story.LockTable
import studio.script.model.story.PhotoTable
import studio.script.model.story.SocialTable

/** One moment of an evening. Without a [hand] he is taken to have everything that lies in a file. */
internal class Stand(
    val step: Step,
    val hand: Vm.Hand?,
) {
    fun next(step: Step): Stand = Stand(step, hand?.after(step))
}

/**
 * What puts a thing that an answer points at into his hands on this evening, by the rules of [Vm.Hand]: a line of the script,
 * a paper, or the right answer at a lock. In doubt it says yes. Then the search only compares more places than it has to.
 */
internal class RoadThings(
    private val pack: EpisodePack,
    private val files: List<FileDef>,
) {
    private val photos =
        PhotoTable.TABLE
            .of(pack)
            ?.photos
            .orEmpty()
    private val posts =
        SocialTable.TABLE
            .of(pack)
            ?.rows
            .orEmpty()
    private val locks =
        LockTable.TABLE
            .of(pack)
            ?.locks
            .orEmpty()
    private val changes =
        EditTable.TABLE
            .of(pack)
            ?.edit
            .orEmpty()
            .mapTo(mutableSetOf()) { it.at.pc }
    private val here = FileOrigin(pack.header.season, pack.header.episode)
    private val folded = mutableMapOf<String, String>()

    /** The papers without which he cannot have it. */
    fun pins(thing: Target): List<PinId> =
        files(thing).map { it.visibleFrom }.filterIsInstance<FileVisibility.Granted>().map { it.pin } +
            listOfNotNull((thing as? Target.Pin)?.id)

    /** Whether the line at [pc] shows it, opens its file, or changes the words of a message. */
    fun brings(
        pc: Int,
        thing: Target,
    ): Boolean = pack.ops[pc].says(thing) || pc in lines(thing) || (thing is Target.Message && pc in changes)

    /** Whether this answer tells it, or opens the lock before it. */
    fun brings(
        answer: OptionKey,
        thing: Target,
    ): Boolean {
        val option = pack.interactions[answer.interaction].options[answer.option]
        val doors = doors(thing)
        val opens = locks.any { it.before in doors && pack.ops.getOrNull(it.ask) == Op.Ask(answer.interaction) }
        return option.outcome.any { it.says(thing) } || (opens && option.result == ChoiceResult.RIGHT)
    }

    private fun lines(thing: Target): List<Int> {
        val gates = files(thing).map { it.visibleFrom }.filterIsInstance<FileVisibility.AtAnchor>()
        val post = (thing as? PostTarget)?.id ?: (thing as? CommentTarget)?.id
        val rows = posts.filter { it.id == post }
        val under = rows.filterIsInstance<Comment>().map { it.on }
        return gates.filter { it.origin == here }.map { it.pc } + photos(thing).mapNotNull { it.after } +
            (rows + posts.filter { it.id in under }).map { it.at.pc }
    }

    private fun doors(thing: Target): List<Door> =
        files(thing).map { Door.Folder(it.details.folder) } +
            photos(thing).flatMap { photo -> listOfNotNull(Door.Phone(photo.phone), photo.album?.let(Door::Album)) }

    /** The file itself, the one that is this picture, or the one that holds this old conversation. */
    private fun files(thing: Target): List<FileDef> {
        if (thing is Target.Message) return files.filter { it.source == FileContent.OldChat(thing.thread) }
        val asset = thing.asset() ?: return emptyList()
        return files.filter { it.id == asset || it.source == FileContent.Image(asset) }
    }

    private fun photos(thing: Target) = thing.asset()?.let { asset -> photos.filter { it.asset == asset } }.orEmpty()

    private fun Target.asset(): AssetId? =
        when (this) {
            is Target.File -> id
            is Target.Line -> file
            is LogRowTarget -> file
            is Target.Hotspot -> asset
            is DetailTarget -> asset
            else -> null
        }

    /** What a picture or a voice note says stands nowhere here, and which picture it is only the head of the pack knows. */
    private fun Op.says(thing: Target): Boolean {
        val body = (this as? Op.Say)?.body ?: return false
        if (body !is Body.Text) return thing is Target.Message || thing.asset() != null
        return thing is Target.Message && fold(thing.fragment) in fold(body.text)
    }

    private fun fold(text: String) = folded.getOrPut(text) { Fold.normalize(text) }
}
