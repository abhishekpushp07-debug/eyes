package studio.engine.casefile

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import studio.engine.query.CaseFile
import studio.script.model.story.CaseTable

/** An answer that he put away, and the place on his road where the story took it out again. */
internal class Sealed(
    val given: Given,
    val seal: CaseTable.Seal,
    val evening: Chapter,
    val opened: Place?,
)

internal fun Book.sealed(): List<Sealed> =
    chapters.flatMap { evening ->
        evening.answers.mapNotNull { given ->
            given.seal?.let { seal -> Sealed(given, seal, evening, seal.opens.mapNotNull(::reached).minOrNull()) }
        }
    }

/** Closed they carry their day and nothing else. Opened they show his own words, and the papers he laid with them. */
internal fun Book.envelopes(): PersistentList<CaseFile.Envelope> =
    sealed()
        .map { envelope ->
            val given = envelope.given
            val place = envelope.evening.place(given.from)
            val day = day(envelope.evening.date(place))
            val closed = CaseFile.Envelope(envelope.seal.id, day, place.at)
            if (envelope.opened == null) closed else closed.copy(said = given.answer.said, exhibits = numbers(given))
        }.toPersistentList()

/** The papers of an answer by their numbers. */
internal fun Book.numbers(given: Given): PersistentList<Int> = given.exhibits.mapNotNull(::number).toPersistentList()
