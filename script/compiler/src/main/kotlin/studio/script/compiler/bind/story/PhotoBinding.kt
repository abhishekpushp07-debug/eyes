package studio.script.compiler.bind.story

import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.StoryInstant
import studio.script.compiler.ast.Item
import studio.script.compiler.bind.ArtBinding
import studio.script.compiler.check.SeasonCheck
import studio.script.compiler.check.SeasonInput
import studio.script.compiler.lower.LoweredEpisode
import studio.script.model.story.Photo
import studio.script.model.story.PhotoTable
import studio.script.model.story.RowFault
import studio.script.model.story.StoryTable

/** `[[photo]]` and `[[album]]`, as the writer types them. */
internal val photoRows: StoryTable<PhotoTable> = StoryTable(PhotoTable.TABLE.name, PhotoTable.serializer())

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
                        input.phones.fault(photo.phone) ?: photo.fault(messages) ?: input.arrival(episode, photo)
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

    private fun SeasonInput.messages(): List<Sent> =
        tree.episodes.flatMap { it.bindings.overrides.art.values }.mapNotNull { art ->
            val at = tree.resolved.times[art.item.ref].takeIf { art.item !is Item.Pin }
            at?.let { Sent(art, it) }
        }

    private class Sent(
        val art: ArtBinding,
        val at: StoryInstant,
    ) {
        val line: String get() = "${art.item.ref.file.substringAfterLast('/')} line ${art.item.ref.line}"
    }

    /** One file says one thing, in the gallery and in the conversation that carried it. */
    private fun Photo.fault(messages: List<Sent>): String? =
        messages.filter { asset.value in it.art.assets }.firstNotNullOfOrNull { sent ->
            val taken = sent.art.taken
            val by = sent.art.device
            val shutter = made
            when {
                shutter != null && shutter > sent.at -> {
                    "made is ${shutter.clock} on ${shutter.date}, later than the message that sends it, " +
                        "${sent.line} at ${sent.at.clock} on ${sent.at.date}"
                }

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

private const val ALBUM = "album"
private const val PHOTO = "photo"

private fun <T> List<T>.faults(
    table: String,
    fault: (T) -> String?,
): List<RowFault> = mapIndexedNotNull { row, value -> fault(value)?.let { RowFault(table, row, it) } }
