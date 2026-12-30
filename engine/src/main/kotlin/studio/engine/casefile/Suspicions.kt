package studio.engine.casefile

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import studio.engine.query.CaseFile
import studio.kernel.ContactId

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
