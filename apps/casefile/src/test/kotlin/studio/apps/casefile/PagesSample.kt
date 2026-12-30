package studio.apps.casefile

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import studio.engine.query.CaseFile
import studio.kernel.PinId
import studio.kernel.StoryClock
import studio.kernel.StoryInstant
import studio.script.model.ir.AssetRef

/** The ten evenings with three papers and one answer that stands on two of them. */
internal object PagesSample {
    const val TAG = 1
    const val SHEET = 2
    const val PHOTO = 3
    private const val ASKED = 7
    private const val MANY = 200
    private const val LATE = 1_270
    private val lateOn = { day: Int -> StoryInstant(EveningSample.date(day), StoryClock(LATE)) }
    val picture = AssetRef("face", "image", false, hash = "face")

    private fun paper(
        number: Int,
        title: String,
        words: String,
        from: String?,
    ) = CaseFile.Exhibit(number, PinId("pin.$number"), title, words, from, EveningSample.ONE, lateOn(number))

    val exhibits =
        persistentListOf(
            paper(TAG, "A key tag", "Blue plastic. Somebody has scratched a 2 into it.", "Olm"),
            paper(SHEET, "The sign-in sheet", "Tarn came at 9:05 PM and never signed out.", null),
            paper(PHOTO, "The corridor", "The lamp at the end was still on.", "Tarn"),
        )
    val fact =
        CaseFile.Fact(
            CaseFile.Answer(EveningSample.ONE, ASKED, "Who opened the room?", "Wick had a key.", lateOn(PHOTO)),
            persistentListOf(TAG, SHEET),
        )
    val file = EveningSample.file().copy(exhibits = exhibits, proved = persistentListOf(fact))

    fun many(): CaseFile =
        file.copy(exhibits = List(MANY) { paper(it.inc(), "Paper ${it.inc()}", "Words", null) }.toPersistentList())
}
