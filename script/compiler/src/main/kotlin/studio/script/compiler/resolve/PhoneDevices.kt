package studio.script.compiler.resolve

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import studio.kernel.ContactId
import studio.kernel.PhoneId
import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.lex.Lexer
import studio.script.compiler.lex.RawLine
import studio.script.compiler.read.TitleSource
import studio.script.compiler.read.TomlSource
import studio.script.compiler.sem.NoteWord
import studio.script.compiler.sem.StoryNote
import studio.script.compiler.sem.StoryNotes
import studio.script.compiler.sem.plain
import studio.script.model.Cast
import studio.script.model.story.Device
import studio.script.model.story.PhonesTable
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path

/**
 * Whose phone is whose and which keys of its look are written, before any script is resolved. The whole file and its
 * faults are read with the rest of the book.
 */
internal object PhoneDevices {
    private val loose = Json { ignoreUnknownKeys = true }

    @Serializable
    private data class Owners(
        val phone: List<Owner>,
    )

    @Serializable
    private data class Owner(
        val id: String,
        val owner: String,
        val guests: List<String> = emptyList(),
        val folders: List<String> = emptyList(),
        val profile: JsonObject = JsonObject(emptyMap()),
    )

    /** Empty for a title on one phone, which is every title without PHONE notes and without the file. */
    fun of(
        source: TitleSource,
        scripts: () -> List<EpisodeAst>,
    ): Map<Device, Set<String>> {
        val file = source.book[PhonesTable.TABLE.name]
        if (file == null && source.scripts.none { it.changesPhones() }) return emptyMap()
        return file?.let(::read) ?: plain(source.written, scripts()).associateWith { emptySet() }
    }

    private fun read(file: Path): Map<Device, Set<String>>? =
        TomlSource.read(file).getOrNull()?.let { source ->
            try {
                val rows = loose.decodeFromJsonElement(Owners.serializer(), source.data).phone
                rows.associate {
                    val guests = it.guests.map(::ContactId)
                    Device(PhoneId(it.id), ContactId(it.owner), guests = guests, folders = it.folders) to
                        it.profile.keys
                }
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
            .flatMap { StoryNotes.read(it, it.phoneNotes(), cast).notes<StoryNote.Phone>() }
            .mapNotNull { cast.resolve(it.note.who)?.id }
            .distinct()
            .map { Device(PhoneId(it.value.replace("-", "")), it) }
            .distinctBy { it.id }

    /** Read with the parser's own eyes, but without parsing a title that has no such line. */
    private fun Path.changesPhones(): Boolean =
        letters().lineSequence().any { line ->
            val note = if (NoteWord.PHONE.text in line) Lexer.lex(line, FIRST) as? RawLine.Note else null
            note != null && NoteWord.PHONE.opens(note.text.plain().trim())
        }

    /** A file that is no text is reported where it is read as a script. */
    private fun Path.letters(): String =
        try {
            Files.readAllBytes(this).decodeToString()
        } catch (_: IOException) {
            ""
        }

    private const val FIRST = 1
}
