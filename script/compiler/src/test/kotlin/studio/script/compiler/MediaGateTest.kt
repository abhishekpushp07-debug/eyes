package studio.script.compiler

import studio.kernel.AssetId
import studio.script.compiler.assets.MediaLimit
import studio.script.compiler.assets.kilobytes
import studio.script.compiler.report.MediaGate
import studio.script.compiler.report.MediaWeights
import studio.script.model.ir.AssetRef
import studio.script.model.ir.EpisodePack
import studio.script.model.story.FilmWords
import studio.script.model.story.MomentMark
import studio.testkit.Fixtures
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

@Suppress("MagicNumber") // Kilobytes of the sample.
internal class MediaGateTest {
    private fun faults(
        change: Map<String, Int> = emptyMap(),
        pack: EpisodePack = MediaSample.pack(),
    ): List<String> = MediaGate(MediaWeights(MediaSample.files(change))).faults(listOf(pack))

    @Test
    fun theSampleIsAllowed() = assertEquals(emptyList(), faults())

    @Test
    fun whatIsTooHeavySaysByHowMuchAndWhichFile() {
        assertEquals(
            "Episode 3: place room weighs 3,001 KB of 3,000 KB. Drop a stand or make the rounds smaller. " +
                "Heaviest: room 2,621 KB, room-round 240 KB, room-door 140 KB.",
            faults(mapOf("place/room.glb" to 2_621)).single(),
        )
        assertContains(faults(mapOf("model/box.glb" to 701)).single(), "model box weighs 701 KB of 700 KB")
        val small = faults(mapOf("film/call-360.mp4" to 7_301)).single()
        assertContains(small, "its films in the small size weighs 8,001 KB of 8,000 KB")
        assertContains(small, "Heaviest: call 7,301 KB, cart 700 KB.")
        assertContains(
            faults(mapOf("film/cart-540.mp4" to 21_501)).single(),
            "large size weighs 24,001 KB of 24,000 KB",
        )
        assertContains(faults(mapOf("img/e3/photo.webp" to 9_500)).single(), "everything but films weighs 12,")
    }

    @Test
    fun aPhoneWithoutTheBetterFormMustBeAbleToAnswer() {
        val hidden = faults(pack = MediaSample.pack(side = "back")).single()
        assertContains(hidden, "model box: option 1 of question 3 cannot be given in its pictures.")
        assertContains(faults(mapOf("place/room-door.webp" to -1)).single(), "place room needs the picture room-door")
    }

    @Test
    fun whatThePhoneWouldLeaveOutWithoutAWordIsSaidHere() {
        val said = faults(pack = MediaSample.pack(place = MediaSample.room("crate"))).single()
        assertContains(said, "places.room left out")
        assertContains(said, "lamp")
    }

    @Test
    fun aPosterMayNotGiveAMomentAway() {
        val told = MomentMark(4, 9, "A hand on the latch.", AssetId("call-poster"))
        val film = MediaSample.film("call").copy(words = FilmWords(listOf(told)))
        val pack = MediaSample.pack(films = listOf(film, MediaSample.film("cart")))
        assertContains(faults(pack = pack).single(), "the poster of call is also the still of one of its moments")
    }

    @Test
    fun whatNobodyShowsAndWhatIsNotMadeYetAreNamed() {
        assertEquals(
            "assets/place/cellar.glb is in the folder and nobody shows it. Bind it or delete it.",
            faults(mapOf("place/cellar.glb" to 10, "place/room.json" to 9)).single(),
        )
        val refs = listOf(AssetRef("photo", "image", true))
        assertEquals(emptyList(), faults(pack = MediaSample.pack(header = MediaSample.header(false, refs))))
        val release = MediaSample.pack(header = MediaSample.header(true, refs))
        assertEquals("Episode 3: image photo is still a placeholder.", faults(pack = release).single())
    }

    @Test
    fun theTableOfTheDocumentIsTheTableOfTheCode() {
        val page = Files.readString(Fixtures.repoRoot().resolve("docs/budgets.md"))
        for (limit in MediaLimit.entries) assertContains(page, "| ${limit.label} | ${kilobytes(limit.bytes)} |")
    }
}
