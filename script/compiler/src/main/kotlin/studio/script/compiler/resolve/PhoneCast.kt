package studio.script.compiler.resolve

import studio.kernel.AppId
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.PhoneId
import studio.kernel.SeasonId
import studio.kernel.Slug
import studio.kernel.ThreadId
import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.ast.Item
import studio.script.compiler.bind.fileDeclarations
import studio.script.compiler.read.TitleSource
import studio.script.compiler.sem.StoryNote
import studio.script.compiler.sem.StoryNotes
import studio.script.model.Cast
import studio.script.model.ContactKind
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ThreadNames
import studio.script.model.story.Device
import studio.script.model.story.PhonesTable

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
    phones: Map<Device, Set<String>>,
    episodes: Map<SeasonId, List<EpisodeAst>>,
) {
    val devices: List<Device> = phones.keys.toList()
    val names: List<String> = devices.map { it.id.value }
    private val looks = phones.entries.associate { (device, keys) -> device.id to keys }
    private val written = source.written
    private val player = written.contacts.find { it.kind == ContactKind.ME }?.id
    private val script by lazy { PhoneScript(source, this) }
    private val files by lazy {
        source
            .fileDeclarations()
            .getOrNull()
            ?.files
            .orEmpty()
    }
    private val apps = source.manifest.apps.mapTo(mutableSetOf()) { it.label }

    /** By phone, in the order in which the script names them, after those that cast.toml gives to this phone itself. */
    private val threads: Map<PhoneId, List<ThreadDef>> =
        episodes.values
            .flatten()
            .flatMap(::headings)
            .groupBy({ it.first }, { it.second })
            .let { found ->
                devices.associate {
                    it.id to
                        found[it.id].orEmpty().distinct().fold(own(it)) { all, name ->
                            val chat = thread(it, name)
                            if (all.any { one -> one.id == chat.id } ||
                                twin(all, chat, name) != null
                            ) {
                                all
                            } else {
                                all + chat
                            }
                        }
                }
            }.mapValues { (_, all) -> all.distinctBy { it.id } }

    /** An app lies on every phone under one heading, so what cast.toml says of it stays as it is. */
    val cast: Cast = Cast(written.contacts, threads.values.flatten() + written.threads.filter { isApp(it.written) })

    /** For the pack: the phones as [written] in their file, with their whole look and the conversations of the script. */
    fun table(written: PhonesTable?): PhonesTable =
        PhonesTable(
            (written?.devices ?: devices).map {
                val owner =
                    this.written.contacts
                        .find { who -> who.id == it.owner }
                        ?.name
                        .orEmpty()
                val look = it.lookOn(source.manifest.phone, owner, looks[it.id].orEmpty())
                it.copy(threads = conversations(it.id).toList(), profile = look)
            },
        )

    fun conversations(phone: PhoneId): Set<ThreadId> = threads[phone].orEmpty().mapTo(linkedSetOf()) { it.id }

    /** The phone on which this paper lies, in its folder. Null for what is no row of files.toml. */
    fun holding(file: AssetId): Device? = files.find { it.id == file }?.let { lies(it.details.folder) }

    /** The phones on which an old chat is read, for its file lies there. Null for a chat of now, and for one without a file. */
    fun reading(chat: ThreadId): Set<PhoneId>? {
        if (cast.threads.none { it.id == chat && it.kind == ThreadKind.ARCHIVE }) return null
        val papers = files.filter { it.link.key == "thread" && it.link.value == chat.value }
        return papers.map { lies(it.details.folder).id }.toSet().ifEmpty { null }
    }

    /** Every evening on which he holds a phone, in the order of the story. */
    private val held: List<Triple<PhoneId, SeasonId, Int>> by lazy {
        episodes.flatMap { (season, all) ->
            all.flatMap { episode ->
                val turns = notes(episode).notes<StoryNote.Phone>().mapNotNull { turn(it.note) }
                turns.map { Triple(it.device.id, season, episode.number) }
            }
        }
    }

    /**
     * From which evening of this [season] on he has held the phone on which this folder lies. That is its first one when he held
     * it in a season before, and null when he takes it up only later or never.
     */
    fun heldFrom(
        season: SeasonId,
        folder: String,
    ): Int? {
        val phone = lies(folder).id
        val (_, first, evening) = held.find { it.first == phone } ?: return null
        val order = source.manifest.seasons.map { it.id }
        return when {
            first == season -> evening
            order.indexOf(first) < order.indexOf(season) -> FIRST_EVENING
            else -> null
        }
    }

    private fun lies(folder: String): Device = devices.find { folder in it.folders } ?: devices.first()

    /** Null before the first note, and for a name that has no phone. */
    fun turnAt(
        notes: StoryNotes,
        line: Int,
    ): Turn? = notes.phoneAt(line)?.note?.let(::turn)

    fun turn(note: StoryNote.Phone): Turn? {
        val (device, who) = named(note.who) ?: return null
        val holder = if (note.holder == null) who else written.resolve(note.holder)?.id
        return holder?.let { Turn(device, it, note) }
    }

    /** By the id of a phone, for somebody who has two, or by a name of the cast. With whoever holds it if nobody else is named. */
    private fun named(name: String): Pair<Device, ContactId>? {
        devices.find { it.id.value == name }?.let { return it to it.owner }
        val who = written.resolve(name)?.id ?: return null
        val device = devices.find { it.owner == who } ?: devices.find { who in it.guests } ?: return null
        return device to who
    }

    /** The same script with one conversation for each heading and phone, and the owner of a phone as the player on it. */
    fun settle(episode: EpisodeAst): EpisodeAst = script.settle(episode)

    fun notes(episode: EpisodeAst): StoryNotes = StoryNotes.read(episode, episode.phoneNotes(), written, names)

    /** What the heading becomes on this phone. Whoever is rung by another of their names is on the line that the first one opened. */
    fun conversation(
        device: Device,
        heading: String,
    ): String {
        val here = thread(device, heading.trim())
        val all = threads[device.id].orEmpty()
        val line = all.find { it.kind == ThreadKind.CALL && it.id == here.id }
        return (line ?: twin(all, here, heading.trim()) ?: here).written
    }

    /** The chat with the same person under another of their names, where cast.toml says nothing of this [heading]. */
    private fun twin(
        all: List<ThreadDef>,
        chat: ThreadDef,
        heading: String,
    ): ThreadDef? {
        if (shared(heading) != null || chat.members.isEmpty() || all.any { it.id == chat.id }) return null
        return all.find { it.kind == chat.kind && it.host == chat.host && it.members == chat.members && isBare(it) }
    }

    /** A chat that is named after its person. "Ash (old number)" of cast.toml is one of its own, whatever its title says. */
    private fun isBare(chat: ThreadDef): Boolean {
        val name = chat.written.substringAfter('/')
        val free = written.threads.none { it.written == name } || written.resolve(name) != null
        return free && written.resolve(chat.title) != null
    }

    /** Whether this heading or name is the owner of the phone. */
    fun owns(
        device: Device,
        name: String,
    ): Boolean = written.resolve(name)?.id == device.owner

    fun isApp(heading: String): Boolean = heading.trim() in apps

    /** A group of cast.toml that does not name the owner of this phone. */
    fun outside(
        device: Device,
        name: String,
    ): Boolean = shared(name)?.let { it.kind == ThreadKind.GROUP && device.owner !in it.members } == true

    /** The conversation with this heading whose id keeps it on another phone. */
    fun elsewhere(
        device: Device,
        name: String,
    ): ThreadId? =
        written.threads
            .filter { it.written == name }
            .map { it.id }
            .find { id -> devices.any { it != device && id.value.startsWith(it.prefix) } }

    private fun headings(episode: EpisodeAst): List<Pair<PhoneId, String>> {
        val notes = notes(episode)
        return episode.items.filterIsInstance<Item.ThreadSwitch>().mapNotNull { item ->
            val name = item.name.trim()
            turnAt(notes, item.ref.line)?.takeIf { !isApp(name) }?.let { it.device.id to name }
        }
    }

    /** Conversations whose id begins with the phone are written for this phone alone. */
    private fun own(device: Device): List<ThreadDef> =
        written.threads
            .filter { it.id.value.startsWith(device.prefix) }
            .map { it.on(device.heading(it.written), it.id, others(device, it)) }

    /** The player and everybody but the owner, whether or not the file counts either of them. A call has the other end alone. */
    private fun others(
        device: Device,
        chat: ThreadDef,
    ): List<ContactId> {
        if (chat.kind == ThreadKind.CALL) return chat.members - device.owner
        return listOfNotNull(player) + (chat.members - setOfNotNull(player, device.owner))
    }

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
        return own
            ?: shared.on(
                device.heading(name),
                ThreadId(Slug.of(device.prefix + shared.id.value)),
                others(device, shared),
            )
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

    companion object {
        private const val FIRST_EVENING = 1

        /** Null for a title on one phone. */
        fun of(source: TitleSource): PhoneCast? {
            val episodes by lazy { source.manifest.seasons.associate { it.id to SeasonAssembler.scripts(source, it) } }
            val phones = PhoneDevices.of(source) { episodes.values.flatten() }
            return if (phones.isEmpty()) null else PhoneCast(source, phones, episodes)
        }
    }
}

/** How this phone writes a heading. */
internal fun Device.heading(name: String): String = "$id/${name.trim()}"

internal fun EpisodeAst.phoneNotes(): List<BuilderNote> =
    items.filterIsInstance<Item.Note>().map { BuilderNote(it.text, it.ref, null) }
