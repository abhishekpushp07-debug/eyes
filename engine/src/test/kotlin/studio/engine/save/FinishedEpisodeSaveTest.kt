package studio.engine.save

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.persistentSetOf
import studio.engine.miniSave
import studio.engine.world.Carry
import studio.engine.world.EpisodeResult
import studio.engine.world.EpisodeResult.SeasonFacts
import studio.engine.world.SeasonState
import studio.engine.world.Stats
import studio.kernel.ContactId
import studio.kernel.Outcome
import studio.kernel.PhoneId
import studio.kernel.ProblemCode
import studio.kernel.SaveFormat
import studio.kernel.ThreadId
import studio.script.model.CanonicalJson
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs

/** What stays of a finished episode beside its result. Both parts leave no trace as long as nobody writes them. */
internal class FinishedEpisodeSaveTest {
    private val plain = EpisodeResult(Carry(), Stats())
    private val nell = ContactId("nell")
    private val second = SeasonFacts(names = persistentMapOf(nell to "The one at the gate"))
    private val facts =
        SeasonFacts(
            members =
                persistentMapOf(
                    ThreadId("desk") to persistentListOf(nell),
                    ThreadId("empty") to persistentListOf(),
                ),
            presence = persistentMapOf(nell to "last seen 21:40"),
            names = persistentMapOf(nell to "Nell"),
            threads = persistentSetOf(ThreadId("desk"), ThreadId("empty")),
            phones = persistentMapOf(PhoneId("second") to second),
        )

    @Test
    fun anOldResultKeepsItsBytes() {
        val old = json(plain)
        for (name in listOf("edition", "facts")) assertFalse("\"$name\"" in old, name)
        assertEquals(plain, saved(old).single())
        val one = json(plain.copy(facts = second))
        for (name in listOf("members", "presence", "threads", "phones")) assertFalse("\"$name\"" in one, name)
    }

    @Test
    fun whatHeSawOfPeopleComesBackForEachPhone() {
        val whole = plain.copy(edition = "abc", facts = facts)
        assertEquals(listOf(whole), saved(json(whole)))
    }

    @Test
    fun aDamagedNameOfAChatOrAPhoneIsRefused() {
        val good = json(plain.copy(facts = facts))
        for (name in listOf("desk", "nell", "second")) {
            val bytes = good.replace("\"$name\"", "\"Not an id\"").encodeToByteArray()
            val answer = SaveCodec.decode(SaveCodec.envelope(SaveFormat.CURRENT, bytes))
            assertEquals(ProblemCode.SAVE_CORRUPT, assertIs<Outcome.Err>(answer, name).problems.single().code)
        }
    }

    private fun json(result: EpisodeResult): String {
        val file = miniSave().copy(season = SeasonState(persistentListOf(result)))
        return CanonicalJson.encode(SaveFile.serializer(), file).decodeToString()
    }

    private fun saved(json: String): List<EpisodeResult> {
        val file = SaveCodec.decode(SaveCodec.envelope(SaveFormat.CURRENT, json.encodeToByteArray()))
        return assertIs<Outcome.Ok<SaveFile>>(file).value.season.results
    }
}
