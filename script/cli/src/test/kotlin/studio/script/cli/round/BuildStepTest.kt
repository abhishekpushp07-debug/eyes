package studio.script.cli.round

import org.junit.Test
import studio.kernel.TitleId
import studio.script.cli.PracticeTitle
import studio.script.cli.Refusal
import studio.script.cli.TitleFolder
import studio.script.cli.releasedThrough
import studio.script.cli.with
import studio.script.model.CanonicalJson
import studio.script.model.Cast
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.OptionDef
import studio.script.model.pack.PackCodec
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

internal class BuildStepTest {
    private val whole = PracticeTitle.folder
    private val slots = listOf(PracticeTitle.FIRST, PracticeTitle.SECOND)

    private fun TitleFolder.change(
        slot: String,
        change: (EpisodePack) -> EpisodePack,
    ): TitleFolder {
        val path = "$slot.pack"
        val pack = checkNotNull(PackCodec.V1.decode(files.getValue(path)).getOrNull())
        return TitleFolder(this.pack, files + (path to PackCodec.V1.encode(change(pack).withHashes())))
    }

    /** Another word in the data of this episode, wherever it stands there. */
    private fun TitleFolder.write(
        slot: String,
        old: String,
        new: String,
    ) = change(slot) { pack ->
        val text = CanonicalJson.encode(EpisodePack.serializer(), pack).decodeToString()
        assertTrue(old in text, "$slot must have $old")
        checkNotNull(EpisodePack.decode(text.replace(old, new).encodeToByteArray()).getOrNull())
    }

    private fun step(
        now: TitleFolder,
        earlier: TitleFolder = whole,
    ) = BuildStep(earlier, now)

    private fun BuildStep.says() = findings.map { it.says.substringBefore(" is not in this build") }

    @Test
    fun aCorrectedSpellingCostsNothing() {
        assertEquals(slots.associateWith { Change.NONE }, step(whole).changes)
        val corrected = step(whole.write(PracticeTitle.FIRST, "Please tell me", "Pleese tell me"))
        assertEquals(mapOf(slots.first() to Change.WORDS, slots.last() to Change.NONE), corrected.changes)
        assertEquals(emptyList(), corrected.findings)
    }

    @Test
    fun aNewAnswerIsBuiltDifferentlyAndNamesTheEpisode() {
        val step =
            step(
                whole.change(PracticeTitle.SECOND) { pack ->
                    val (first, others) = pack.interactions.first() to pack.interactions.drop(1)
                    val more = first.copy(options = first.options + OptionDef("Say nothing"))
                    pack.run { EpisodePack(header, ops, listOf(more) + others, pages, pins, places, assets, direction) }
                },
            )
        assertEquals(mapOf(slots.first() to Change.NONE, slots.last() to Change.BUILT), step.changes)
        assertTrue(step.lines().last().startsWith("s1/e02: built differently"), step.lines().last())
        assertEquals(emptyList(), step.findings)
    }

    @Test
    fun aPinAndAFlagThatAPlayerMayHoldAreMissed() {
        val pin = slots.fold(whole) { title, slot -> title.write(slot, "\"P01\"", "\"P91\"") }
        assertEquals(listOf("The pin P01 of s1/e01"), step(pin).says())
        assertEquals(Clears.WRITER, step(pin).findings.single().clears)
        val flag = whole.write(PracticeTitle.FIRST, "\"KEPT\"", "\"HELD\"")
        assertEquals(listOf("The flag KEPT of s1/e01"), step(flag).says())
    }

    @Test
    fun aPersonAConversationAndAPictureAreMissedOnceSomebodyHasSeenThem() {
        val cast = whole.pack.cast
        val without = Cast(cast.contacts.filter { it.id.value != "porter" }, cast.threads.filter { it.id.value != "back-room" })
        val now = whole.with(whole.pack.copy(cast = without, assets = whole.pack.assets - "vault-door"))
        val expected = listOf("person porter", "conversation back-room", "picture vault-door", "picture vault-door.depth")
        assertEquals(expected.dropLast(1).map { "The $it of s1/e02" }, step(now).says())
        assertEquals(emptyList(), step(now, whole.releasedThrough(PracticeTitle.FIRST).folder).findings)
    }

    @Test
    fun anEpisodeThatIsGoneAndAnotherTitleAreNoStep() {
        val short = whole.releasedThrough(PracticeTitle.FIRST).folder
        val step = step(short)
        assertEquals(mapOf(slots.first() to Change.WORDS, slots.last() to Change.GONE), step.changes)
        assertEquals(RoundFinding(Clears.US, "s1/e02 is not in this build any more"), step.findings.first())
        assertEquals(emptyList(), step(whole, short).findings)
        val other = whole.with(whole.pack.copy(manifest = whole.pack.manifest.copy(id = TitleId("other"))))
        assertFailsWith<Refusal> { step(other) }
    }
}
