package studio.script.compiler.resolve

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.PhoneId
import studio.kernel.Slug
import studio.kernel.ThreadId
import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.ast.Item
import studio.script.compiler.read.TitleSource
import studio.script.compiler.read.TomlSource
import studio.script.compiler.sem.StoryNote
import studio.script.compiler.sem.StoryNotes
import studio.script.model.Cast
import studio.script.model.ContactKind
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ThreadNames
import studio.script.model.story.Device
import studio.script.model.story.PhonesTable
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path

/** Who holds which phone, and the note that says so. Two notes for the same phone are two turns. */
internal data class Turn(
    val device: Device,
    val holder: ContactId,
    val note: StoryNote.Phone,
)

/**
 * A title that is told on several phones. Every heading belongs to the phone it stands on, so the same two people have one
 * conversation on each of their phones. The rest of the compiler reads the changed script and cast and needs no word of this.
 */
internal class PhoneCast private constructor(
    private val source: TitleSource,
    private val devices: List<Device>,
    episodes: List<EpisodeAst>,
) {
    private val written = source.written
    private val player = written.contacts.find { it.kind == ContactKind.ME }?.id
    private val apps = source.manifest.apps.mapTo(mutableSetOf()) { it.label }

    /** By phone, in the order in which the script names them, after those that cast.toml gives to this phone itself. */
    private val threads: Map<PhoneId, List<ThreadDef>> =
        episodes
            .flatMap(::headings)
            .groupBy({ it.first }, { it.second })
            .let { found ->
                devices.associate {
                    it.id to
                        (own(it) + found[it.id].orEmpty().map { name -> thread(it, name) })
                }
            }.mapValues { (_, all) -> all.distinctBy { it.id } }

    val cast: Cast = Cast(written.contacts, threads.values.flatten())
    val names: List<String> = devices.map { it.id.value }

    /** For the pack: the phones as [written] in their file, with the conversations that follow from the script. */
    fun table(written: PhonesTable?): PhonesTable =
        PhonesTable((written?.devices ?: devices).map { it.copy(threads = conversations(it.id).toList()) })

    fun conversations(phone: PhoneId): Set<ThreadId> = threads[phone].orEmpty().mapTo(linkedSetOf()) { it.id }

    /** Null before the first note, and for a name that has no phone. */
    fun turnAt(
        notes: StoryNotes,
        line: Int,
    ): Turn? = notes.phoneAt(line)?.note?.let(::turn)

    fun turn(note: StoryNote.Phone): Turn? {
        val who = written.resolve(note.who)?.id ?: return null
        val device = devices.find { it.owner == who } ?: devices.find { who in it.guests } ?: return null
        return Turn(device, who, note)
    }

    /** The same script with one conversation for each heading and phone, and the owner of a phone as the player on it. */
    fun settle(episode: EpisodeAst): EpisodeAst {
        val notes = notes(episode)
        return episode.copy(
            items =
                episode.items.map { item ->
                    val device = turnAt(notes, item.ref.line)?.device
                    when {
                        device == null -> {
                            item
                        }

                        item is Item.ThreadSwitch && item.name.trim() !in apps -> {
                            item.copy(
                                name = conversation(device, item.name.trim()),
                            )
                        }

                        item is Item.Message &&
                            owns(
                                device,
                                item.who,
                            )
                        -> {
                            item.copy(who = source.manifest.vocab.me, me = true)
                        }

                        else -> {
                            item
                        }
                    }
                },
        )
    }

    /** Whoever is rung by another of their names is on the line that the first heading opened. */
    private fun conversation(
        device: Device,
        name: String,
    ): String {
        val here = thread(device, name)
        val line = threads[device.id].orEmpty().find { it.kind == ThreadKind.CALL && it.id == here.id }
        return (line ?: here).written
    }

    fun notes(episode: EpisodeAst): StoryNotes = StoryNotes.read(episode, phoneNotes(episode), written)

    /** Whether this heading or name is the owner of the phone. */
    fun owns(
        device: Device,
        name: String,
    ): Boolean = written.resolve(name)?.id == device.owner

    private fun headings(episode: EpisodeAst): List<Pair<PhoneId, String>> {
        val notes = notes(episode)
        return episode.items.filterIsInstance<Item.ThreadSwitch>().mapNotNull { item ->
            val name = item.name.trim()
            turnAt(notes, item.ref.line)?.takeIf { name !in apps }?.let { it.device.id to name }
        }
    }

    /** Conversations whose id begins with the phone are written for this phone alone. */
    private fun own(device: Device): List<ThreadDef> =
        written.threads
            .filter { it.id.value.startsWith(device.prefix) }
            .map { it.on(device.heading(it.written), it.id, it.members) }

    private fun shared(name: String): ThreadDef? =
        written.threads.find { thread ->
            thread.written == name && devices.none { thread.id.value.startsWith(it.prefix) }
        }

    private fun thread(
        device: Device,
        name: String,
    ): ThreadDef {
        val own = own(device).find { it.written == device.heading(name) }
        val shared = shared(name) ?: undeclared(name)
        // The heading of a call names the one at the other end, and nobody else.
        val members =
            if (shared.kind == ThreadKind.CALL) {
                shared.members - device.owner
            } else {
                listOfNotNull(player) + (shared.members - setOfNotNull(player, device.owner))
            }
        return own ?: shared.on(device.heading(name), ThreadId(Slug.of(device.prefix + shared.id.value)), members)
    }

    private fun undeclared(name: String): ThreadDef {
        val form = ThreadNames.classify(name, source.manifest.vocab).value
        val kind =
            when (form.kind) {
                ThreadKind.SMS, ThreadKind.UNKNOWN_NUMBER -> "messages"
                ThreadKind.CALL -> "calls"
                else -> "chat"
            }
        val host = source.manifest.apps.find { it.label == name } ?: source.manifest.apps.find { it.kind == kind }
        val other = written.resolve(form.title)?.id
        return ThreadDef(
            written.idOf(name, source.manifest.vocab),
            name,
            form.kind,
            form.title,
            host?.id ?: AppId(kind),
            listOfNotNull(other),
        )
    }

    private fun ThreadDef.on(
        heading: String,
        id: ThreadId,
        members: List<ContactId>,
    ) = ThreadDef(id, heading, kind, title, host, members, preexisting)

    private val Device.prefix get() = "$id-"

    private fun Device.heading(name: String) = "$id/${name.trim()}"

    @Serializable
    private data class Owners(
        val phone: List<Owner>,
    )

    @Serializable
    private data class Owner(
        val id: String,
        val owner: String,
        val guests: List<String> = emptyList(),
    )

    companion object {
        private val loose = Json { ignoreUnknownKeys = true }
        private val note = Regex("(?m)^#\\s*PHONE:")

        /** Null for a title on one phone, which is every title without such notes and without the file. */
        fun of(source: TitleSource): PhoneCast? {
            val file = source.book[PhonesTable.TABLE.name]
            if (file == null && source.scripts.none { note.containsMatchIn(it.letters()) }) return null
            val episodes = source.manifest.seasons.flatMap { SeasonAssembler.scripts(source, it) }
            val devices = file?.let(::read) ?: plain(source.written, episodes)
            return if (devices.isEmpty()) null else PhoneCast(source, devices, episodes)
        }

        /** Whose phone is whose, before any script is read. The whole file and its faults are read with the rest of the book. */
        private fun read(file: Path): List<Device>? =
            TomlSource.read(file).getOrNull()?.let { source ->
                try {
                    val rows = loose.decodeFromJsonElement(Owners.serializer(), source.data).phone
                    rows.map { Device(PhoneId(it.id), ContactId(it.owner), guests = it.guests.map(::ContactId)) }
                } catch (_: SerializationException) {
                    null
                } catch (_: IllegalArgumentException) {
                    null
                }
            }

        /** Without the file everybody who is named in a note has a plain phone. */
        private fun plain(
            cast: Cast,
            episodes: List<EpisodeAst>,
        ): List<Device> =
            episodes
                .flatMap { StoryNotes.read(it, phoneNotes(it), cast).notes<StoryNote.Phone>() }
                .mapNotNull { cast.resolve(it.note.who)?.id }
                .distinct()
                .map { Device(PhoneId(it.value.replace("-", "")), it) }
                .distinctBy { it.id }

        private fun phoneNotes(episode: EpisodeAst): List<BuilderNote> =
            episode.items.filterIsInstance<Item.Note>().map { BuilderNote(it.text, it.ref, null) }

        /** One byte is one letter here. A file that is no text is reported where it is read as a script. */
        private fun Path.letters(): String =
            try {
                Files.readString(this, Charsets.ISO_8859_1)
            } catch (_: IOException) {
                ""
            }
    }
}
