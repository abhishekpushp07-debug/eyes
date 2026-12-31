package studio.apps.casefile

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import studio.engine.query.CaseFile
import studio.engine.query.CaseFile.MomentKind
import studio.kernel.ContactId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.TitleId
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.Contact
import studio.script.model.TitleManifest
import studio.script.model.Words
import studio.script.model.pack.TitlePack
import studio.ui.kit.LocalStudioLexicon
import studio.ui.phone.plugin.TitlePictures
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import studio.ui.testkit.matrix

/** Ten evenings with three people, one of them without a name. */
internal object EveningSample {
    const val LAST = 10
    const val NONE = 0
    const val ONE = 1
    const val SOME = 5
    const val FOURTH = 4
    const val EIGHTH = 8
    private const val PAIR = 2
    private const val NORMAL = 1f
    private const val YEAR = 2028
    private const val MONTH = 3
    private const val EVENING = 1_270
    val olm = ContactId("olm")
    val tarn = ContactId("tarn")
    private val nobody = ContactId("wick")
    private val contacts = listOf(Contact(olm, "Olm"), Contact(tarn, "Tarn"))
    private val names = listOf(olm to "Olm", tarn to "Tarn", nobody to "••••")

    private val told =
        listOf(
            MomentKind.FOUND to "The sign-in sheet",
            MomentKind.DECIDED to "I will not tell Tarn about it.",
            MomentKind.PROVED to "Wick had a key.",
            MomentKind.SEALED to "Who switched off the lamp?",
            MomentKind.OPENED to "It was Tarn.",
        )
    private val owed =
        listOf(
            "I will call you back tonight.",
            "Ask about the lamp.",
            "You will get the list back.",
            "One day I tell you where the tag was.",
        )

    fun date(number: Int) = StoryDate(YEAR, MONTH, number)

    fun day(
        number: Int,
        moments: Int = number % told.size,
    ): CaseFile.Day {
        val date = date(number)
        val at = StoryInstant(date, StoryClock(EVENING))
        val rows =
            List(moments.inc()) {
                val (kind, words) = told[(number + it) % told.size]
                CaseFile.Moment(kind, words, at)
            }
        val people = if (number % PAIR == NONE) listOf(olm) else listOf(tarn, nobody)
        return CaseFile.Day(number, date, rows.toPersistentList(), people.toPersistentList())
    }

    fun file(
        days: Int = LAST,
        open: Int = owed.size,
    ): CaseFile =
        CaseFile(
            people = people(if (days == ONE) ONE else names.size),
            days = List(days) { day(it.inc()) }.toPersistentList(),
            open = owed.take(open).map { CaseFile.Question(it, it, null) }.toPersistentList(),
        )

    private fun people(count: Int): PersistentList<CaseFile.Person> =
        names.take(count).map { (id, name) -> CaseFile.Person(id, name, null) }.toPersistentList()

    val pictures = TitlePictures(title(), null)

    private fun title(): TitlePack {
        val manifest = TitleManifest(TitleId("sample"), "A", ONE, ONE, seasons = emptyList())
        val entry = CatalogEntry.from(manifest)
        return TitlePack(manifest, Cast(contacts, emptyList()), emptyMap(), entry, emptyMap(), emptyMap(), false)
    }

    /** On the fourth and the eighth day he suspected somebody when the evening closed. */
    fun suspected(file: CaseFile = file()): CaseFile {
        val nights = listOf(FOURTH to tarn, EIGHTH to nobody)
        val named =
            nights.map { (day, who) ->
                CaseFile.Suspicion(day, day, date(day), who, names.toMap().getValue(who))
            }
        return file.copy(suspected = named.toPersistentList())
    }

    /** On a small phone, in both lights, once with ordinary and once with large Hindi letters. */
    fun look(
        name: String,
        content: @Composable () -> Unit,
    ) {
        for ((language, scale) in listOf("en" to NORMAL, "hi" to ShotConfig.ACCESSIBLE_FONT)) {
            val lexicon = Words.of(language)
            Shot.matrix("$name-$language", scales = listOf(scale), devices = listOf(ShotConfig.PhoneSmall)) {
                CompositionLocalProvider(LocalStudioLexicon provides lexicon, content = content)
            }
        }
    }
}

/** On the evening of its newest day. */
internal fun CaseFileState.show(file: CaseFile): Unit = show(file, file.days.lastOrNull()?.date)
