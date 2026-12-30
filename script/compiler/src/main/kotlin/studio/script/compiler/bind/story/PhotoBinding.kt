package studio.script.compiler.bind.story

import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.StoryClock
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.compiler.ast.Item
import studio.script.compiler.bind.ArtBinding
import studio.script.compiler.check.SeasonCheck
import studio.script.compiler.check.SeasonInput
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.lower.player
import studio.script.compiler.resolve.Context
import studio.script.model.ir.Op
import studio.script.model.story.Photo
import studio.script.model.story.PhotoTable
import studio.script.model.story.RowFault
import studio.script.model.story.StoryTable

/** `[[photo]]` and `[[album]]`, as the writer types them. */
internal val photoRows: StoryTable<PhotoTable> = PhotoTable.TABLE.rows(PhotoTable.serializer())

/** What a gallery cannot know alone: which phones there are, and when a message sent the same file. */
internal object PhotoCheck : SeasonCheck {
    override fun check(input: SeasonInput): List<Problem> {
        val messages = input.messages()
        return input.episodes.flatMap { episode ->
            val written = episode.tables.of(photoRows) ?: return@flatMap emptyList()
            val table = written.value
            val faults =
                table.albums.faults(ALBUM) { input.phones.fault(it.phone) } +
                    table.photos.faults(PHOTO) { photo ->
                        input.phones.fault(photo.phone)
                            ?: photo.fault(messages)
                            ?: input.arrival(episode, photo)
                            ?: over(episode, table, photo, messages)
                            ?: input.spoiler(episode, photo, messages)
                    } +
                    table.faults()
            written.problems(faults, ProblemCode.BIND_ALBUM_INVALID)
        }
    }

    /** Nobody throws away what is still to come. */
    private fun SeasonInput.arrival(
        episode: LoweredEpisode,
        photo: Photo,
    ): String? {
        val line = photo.after?.let(episode.sources.refs::get) ?: return null
        val at = tree.resolved.times[line]
        val deleted = photo.deleted
        if (at == null || deleted == null || deleted >= at) return null
        val added = "line ${line.line} adds it at ${at.clock} on ${at.date}"
        return "deleted is ${deleted.clock} on ${deleted.date}, but $added"
    }

    /** A row that nobody can ever see, unless it takes a picture from the gallery that a conversation still shows. */
    private fun over(
        episode: LoweredEpisode,
        table: PhotoTable,
        photo: Photo,
        messages: List<Sent>,
    ): String? {
        val begins = StoryInstant(episode.pack.header.date, StoryClock(MIDNIGHT))
        if (table.shelf(photo, begins) != PhotoTable.Shelf.Gone || messages.any { it.brings(photo.asset) }) return null
        val days = "its ${table.keepDays} days are over before this episode begins, so nobody can see it"
        return "deleted on ${photo.deleted?.date}, $days, delete it later or raise keepDays"
    }

    /**
     * A picture that somebody sends to this phone was not in its gallery before. The row must not show it earlier, neither
     * from the beginning nor from a line above the message. What the owner himself sends he had already.
     */
    private fun SeasonInput.spoiler(
        episode: LoweredEpisode,
        photo: Photo,
        messages: List<Sent>,
    ): String? {
        val number = episode.pack.header.episode
        val device = phones?.device(photo.phone)
        val first = messages.firstOrNull { it.brings(photo.asset) && (device == null || it.thread in device.threads) }
        if (first == null || first.episode < number || first.from == source.player) return null
        if (first.episode == number && (photo.after ?: BEFORE) >= first.row) return null
        val place = if (first.episode == number) "at" else "the row into episode ${first.episode} with at"
        return "${photo.asset} would lie there before ${first.line} brings it, write $place = that message"
    }

    /** In the order of the story. Some have no minute, and they bring their pictures all the same. */
    private fun SeasonInput.messages(): List<Sent> =
        tree.episodes.flatMap { episode ->
            val lowered = episodes.firstOrNull { it.pack.header.episode == episode.number }
            val ops = lowered?.pack?.ops.orEmpty()
            val refs = lowered?.sources?.refs.orEmpty()
            val sent =
                episode.bindings.overrides.art.values
                    .filter { it.item !is Item.Pin }
            sent.sortedBy { it.item.ref.line }.map { art ->
                val ref = art.item.ref
                val row = ops.indices.firstOrNull { refs[it] == ref && ops[it] !is Op.Enter } ?: BEFORE
                val thread = (tree.resolved.contexts[ref] as? Context.InThread)?.id
                Sent(art, tree.resolved.times[ref], episode.number, row, thread, (ops.getOrNull(row) as? Op.Say)?.from)
            }
        }

    @Suppress("LongParameterList")
    private class Sent(
        val art: ArtBinding,
        val at: StoryInstant?,
        val episode: Int,
        val row: Int,
        val thread: ThreadId?,
        val from: ContactId?,
    ) {
        fun brings(asset: AssetId) = asset.value in art.assets

        fun late(shutter: StoryInstant?): String? {
            if (shutter == null || at == null || shutter <= at) return null
            return "made is ${shutter.clock} on ${shutter.date}, later than the message that sends it, " +
                "$line at ${at.clock} on ${at.date}"
        }

        val line: String get() = "${art.item.ref.file.substringAfterLast('/')} line ${art.item.ref.line}"
    }

    /** One file says one thing, in the gallery and in the conversation that carried it. */
    private fun Photo.fault(messages: List<Sent>): String? =
        messages.filter { it.brings(asset) }.firstNotNullOfOrNull { sent ->
            val taken = sent.art.taken
            val by = sent.art.device
            val shutter = made
            sent.late(shutter) ?: when {
                shutter != null && taken != null && taken != shutter.clock.format() -> {
                    "made says ${shutter.clock}, but [[art]] for ${sent.line} says taken = $taken, say it once"
                }

                device != null && by != null && device != by -> {
                    "device says $device, but [[art]] for ${sent.line} says $by, say it once"
                }

                else -> {
                    null
                }
            }
        }
}

private const val BEFORE = -1
private const val MIDNIGHT = 0
private const val ALBUM = "album"
private const val PHOTO = "photo"

private fun <T> List<T>.faults(
    table: String,
    fault: (T) -> String?,
): List<RowFault> = mapIndexedNotNull { row, value -> fault(value)?.let { RowFault(table, row, it) } }
