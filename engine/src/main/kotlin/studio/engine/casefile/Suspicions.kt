package studio.engine.casefile

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import studio.engine.director.RevealedWorld
import studio.engine.query.CaseFile
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.kernel.ContactId
import studio.script.model.ir.EpisodePack
import studio.script.model.story.SuspectTable

/** Somebody under a face of the night, and the word that stood there. */
internal class Named(
    val contact: ContactId,
    val name: String,
)

/** One for each evening on which he named somebody, oldest first, with the day on which that evening ended. */
internal fun Book.suspicions(): PersistentList<CaseFile.Suspicion> =
    chapters
        .mapNotNull { evening ->
            val date = evening.date(evening.place(evening.view.revealed))
            evening.named?.let { CaseFile.Suspicion(evening.number, day(date), date, it.contact, it.name) }
        }.toPersistentList()

/**
 * The first evening on which he named [who], for "you said so on day four". Null when he never did, and then there is
 * nothing to say.
 */
public fun CaseFile.saidSo(who: ContactId): CaseFile.Suspicion? = suspected.firstOrNull { it.contact == who }

/** Read once in a playback, for only tonight goes on. Null once [frame] belongs to a run that is over. */
public suspend fun TitleSession.echoes(frame: SessionState): CaseFile.Echoes? =
    book(frame)?.echoes(frame.episode.episode)

internal fun Book.echoes(tonight: Int): CaseFile.Echoes {
    val before = chapters.filter { it.number < tonight }
    return CaseFile.Echoes(
        said = suspicions().filter { it.episode < tonight },
        told = before.flatMap { evening -> evening.told.map { (row, who) -> (evening.number to row) to who } }.toMap(),
    )
}

/** The messages of [pack] that have come and say who it was, by their rows. */
internal fun RevealedWorld.told(pack: EpisodePack): Map<Int, ContactId> =
    SuspectTable.TABLE
        .of(pack)
        ?.told
        .orEmpty()
        .mapNotNull { told -> playedAt(told.pc)?.let { it to told.contact } }
        .toMap()
