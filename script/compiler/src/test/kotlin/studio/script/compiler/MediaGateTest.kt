package studio.script.compiler

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.AssetId
import studio.script.compiler.assets.MediaLimit
import studio.script.compiler.assets.kilobytes
import studio.script.compiler.report.MediaGate
import studio.script.compiler.report.MediaWeights
import studio.script.model.ir.AssetRef
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Moment
import studio.script.model.ir.OptionDef
import studio.script.model.ir.RegionAt
import studio.script.model.ir.SetOf
import studio.script.model.ir.Stretch
import studio.script.model.ir.Target
import studio.script.model.scene.PlaceRef
import studio.script.model.scene.RoomThings
import studio.script.model.story.FilmThing
import studio.script.model.story.FilmWords
import studio.script.model.story.HeardLine
import studio.script.model.story.MomentMark
import studio.script.model.story.PlaceTable
import studio.script.model.story.ThingPlace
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
    ): List<String> = MediaGate(MediaWeights(MediaSample.files(change))).faults(listOf(pack)).map { it.sentence }

    /** The same episode with other options in one question. */
    private fun EpisodePack.asking(
        question: Int,
        option: (OptionDef) -> OptionDef,
    ): EpisodePack {
        val old = interactions[question]
        val next = with(old) { InteractionDef(present, tool, resolve, prompt, anchor, options.map(option)) }
        val questions = interactions.map { if (it == old) next else it }
        return EpisodePack(header, ops, questions, direction = direction)
    }

    @Test
    fun theSampleIsAllowed() = assertEquals(emptyList(), faults())

    /** The phone would open the episode without them and say nothing. */
    @Test
    fun aTableThatNobodyCanReadIsNamed() {
        val torn = JsonObject(listOf("films", "walls", "places").associateWith { JsonPrimitive("?") })
        val pack = MediaSample.pack()
        val broken = pack.withTables(emptyMap(), torn.mapValues { torn })
        val named = faults(pack = broken).filter { "cannot be read" in it }
        assertEquals(listOf("films", "walls", "places").map { "s1.e3: $it cannot be read" }, named)
    }

    @Test
    fun whatIsTooHeavySaysByHowMuchAndWhichFile() {
        assertEquals(
            "s1.e3: place room weighs 3,001 KB of 3,000 KB. Drop a stand or make the rounds smaller. " +
                "Heaviest: room 2,621 KB, room-round 240 KB, room-door 140 KB.",
            faults(mapOf("place/room.glb" to 2_621)).single(),
        )
        assertContains(faults(mapOf("model/box.glb" to 701)).single(), "model box weighs 701 KB of 700 KB")
        val small = faults(mapOf("clip/e3/call.mp4" to 7_701)).single()
        assertContains(small, "its films in the small size weighs 8,401 KB of 8,000 KB")
        assertContains(small, "Heaviest: call 7,701 KB, cart 700 KB.")
        assertContains(
            faults(mapOf("clip/e3/cart.large.mp4" to 22_701)).last(),
            "large size weighs 25,201 KB of 24,000 KB",
        )
        val whole = faults(mapOf("img/e3/photo.webp" to 14_000)).single()
        assertContains(whole, "of 12,000 KB. Make one of the heaviest smaller. Heaviest: photo 14,000 KB, room ")
    }

    /** Films of seven megabytes and everything else of almost twelve: each stays inside its own budget. */
    @Test
    fun filmsHaveABudgetBesideTheRest() {
        val full = mapOf("clip/e3/call.mp4" to 6_300, "img/e3/photo.webp" to 9_000)
        assertEquals(emptyList(), faults(full))
        assertContains(faults(full + ("img/e3/photo.webp" to 10_000)).single(), "what else it installs weighs")
    }

    /** The other files of the sample are 3,210 KB, so the picture brings them to 79, 80 and more than 100 percent. */
    @Test
    fun whatIsNearlyFullIsSaidBeforeItIsForbidden() {
        fun near(photo: Int): List<String> {
            val files = MediaSample.files(mapOf("img/e3/photo.webp" to photo))
            return MediaGate(MediaWeights(files)).warnings(listOf(MediaSample.pack())).map { it.sentence }
        }
        assertEquals(emptyList(), near(6_570))
        val warned = "s1.e3: what else it installs weighs 9,600 KB of 12,000 KB, so little is left. Heaviest: photo 6,690 KB,"
        assertContains(near(6_690).single(), warned)
        assertEquals(emptyList(), faults(mapOf("img/e3/photo.webp" to 6_690)), "it still fits")
        assertEquals(emptyList(), near(9_300), "now it is a fault")
        assertContains(faults(mapOf("img/e3/photo.webp" to 9_300)).single(), "weighs 12,210 KB of 12,000 KB. Make one")
    }

    @Test
    fun aVoiceCountsBesideThePictures() {
        val refs = listOf(AssetRef("photo", "image", false), AssetRef("rae-1", "voice", false))
        val pack = MediaSample.pack(header = MediaSample.header(refs = refs))
        assertContains(
            faults(mapOf("voice/e3/rae-1.ogg" to 9_000), pack).single(),
            "weighs 12,210 KB of 12,000 KB. Make one of the heaviest smaller. Heaviest: rae-1 9,000 KB, room 1,200 KB,",
        )
    }

    @Test
    fun aRoomThatStaysOpenIsWeighedOnlyWhereItCame() {
        fun both(
            change: Map<String, Int>,
            isAsked: Boolean,
        ): List<String> {
            val first = MediaSample.pack()
            val next = MediaSample.pack(header = MediaSample.header().copy(episode = 4))
            val quiet = EpisodePack(next.header, next.ops, direction = next.direction)
            val packs = listOf(first, if (isAsked) next else quiet)
            return MediaGate(
                MediaWeights(MediaSample.files(change)),
            ).faults(packs).map { it.sentence.substringBefore(" of ") }
        }
        val heavy = mapOf("place/room.glb" to 2_621)
        assertEquals(listOf("s1.e3: place room weighs 3,001 KB"), both(heavy, isAsked = false))
        assertEquals(2, both(heavy, isAsked = true).size)
        val whole = both(mapOf("img/e3/photo.webp" to 14_000), isAsked = true)
        assertContains(whole.single(), "s1.e3: what else it installs weighs")
    }

    @Test
    fun aPhoneWithoutTheBetterFormMustBeAbleToAnswer() {
        val hidden = faults(pack = MediaSample.pack(side = "back")).single()
        assertContains(hidden, "model box: option 1 of question 3 cannot be given in its pictures.")
        assertContains(
            faults(mapOf("place/room-door.webp" to -1)).single(),
            "place room needs room-door, and the folder",
        )
    }

    @Test
    fun aMissingFileIsNamedWhateverItsNeighboursAreCalled() {
        val sample =
            listOf(
                "place/room.glb",
                "place/room-round.webp",
                "model/box.glb",
                "clip/e3/call.mp4",
            )
        for (path in sample) {
            val name = path.substringAfterLast('/').removeSuffix(".webp")
            assertContains(faults(mapOf(path to -1)).single(), " needs $name, and the folder has none. Make it again.")
        }
        val drawing = mapOf("place/room-door.webp" to -1, "place/room-door.json" to 4)
        assertContains(faults(drawing).single(), "needs room-door,")
    }

    @Test
    fun oneFilmHasALimitOfItsOwn() {
        val long = faults(mapOf("clip/e3/cart.large.mp4" to 13_000)).single()
        assertEquals("s1.e3: film cart weighs 13,000 KB of 12,000 KB. Shorten it.", long)
    }

    @Test
    fun aLargeFilmHoldsAReleaseBackAndNothingElse() {
        val release = MediaSample.pack(header = MediaSample.header(true, emptyList()))
        assertContains(faults(pack = release).first(), "has a large file, and no road brings it to a phone yet")
        assertEquals(emptyList(), faults(mapOf("clip/e3/cart.large.mp4" to -1, "clip/e3/call.large.mp4" to -1)))
    }

    @Test
    fun whereToStandIsAnsweredWithThePictureThatIsSeenFromThere() {
        val pack = MediaSample.pack(MediaSample.room("lamp", "crate"), touched = "by-door")
        assertEquals(emptyList(), faults(pack = pack))
        assertContains(faults(pack = MediaSample.pack(touched = "cellar")).single(), "option 1 of question 1 cannot")
    }

    @Test
    fun whatOnlyAnEyeCanTellApartIsNotFair() {
        val twins =
            MediaSample.room().run {
                PlaceRef(id, label, floors, stands, RoomThings(things.spots.map { it.copy(label = "A cup") }))
            }
        assertEquals(emptyList(), faults(pack = MediaSample.pack(twins)), "both are right")
        val wrong =
            OptionDef("crate", result = ChoiceResult.WRONG, targets = listOf(Target.Hotspot(AssetId("room"), "crate")))
        val one = MediaSample.pack(twins).asking(0) { if (it.label == "crate") wrong else it }
        assertContains(faults(pack = one).single(), "question 1 is answered with lamp, and crate has the same label")
    }

    @Test
    fun aFilmThatIsAskedAboutMustSayInWordsWhatHappens() {
        val call = Target.Hotspot(AssetId("call"), "door")
        val door = FilmThing("door", "The door", listOf(ThingPlace(0, listOf(0.1, 0.1, 0.2, 0.2))))
        val told = FilmWords(heard = listOf(HeardLine(1, 9, "A latch falls.")))

        fun asked(words: FilmWords): List<String> {
            val film = MediaSample.film("call").copy(words = words, things = listOf(door))
            return faults(
                pack =
                    MediaSample
                        .pack(
                            films = listOf(film, MediaSample.film("cart")),
                        ).asking(1) { _ -> OptionDef("door", targets = listOf(call)) },
            )
        }
        assertEquals(emptyList(), asked(told))
        assertContains(asked(FilmWords()).single(), "film call is asked about and says nothing in words")
    }

    @Test
    fun aLineOfTheTextLeadsToEveryMomentThatIsAskedFor() {
        val call = AssetId("call")
        val door = FilmThing("door", "The door", listOf(ThingPlace(0, listOf(0.1, 0.1, 0.2, 0.2))))
        val words = FilmWords(listOf(MomentMark(40, 60, "The lamp goes out.")), listOf(HeardLine(70, 80, "A latch.")))
        val film = MediaSample.film("call").copy(words = words, things = listOf(door))
        val pack = MediaSample.pack(films = listOf(film, MediaSample.film("cart")))

        fun asked(vararg ways: Target) = faults(pack = pack.asking(1) { OptionDef("Then", targets = ways.toList()) })
        val told =
            listOf(Moment(call, 42, 2), Moment(call, 70), Stretch(call, 41, 61, 1), RegionAt(call, 30, "door", 40)) +
                SetOf(setOf(Moment(call, 40), Moment(call, 70)))
        for (way in told) assertEquals(emptyList(), asked(way), "$way")
        val untold =
            mapOf(
                Moment(call, 50, 4) to "46 to 54",
                Moment(call, 60) to "60",
                Stretch(call, 40, 90) to "90",
                Stretch(call, 60, 80) to "60",
                RegionAt(call, 10, "door", 39) to "10 to 39",
                SetOf(setOf(Moment(call, 40), Moment(call, 5))) to "5",
            )
        for ((way, at) in untold) {
            assertContains(asked(way).single(), "film call: question 2 is answered at frame $at, and no line")
        }
        assertEquals(emptyList(), asked(Moment(call, 5), Moment(call, 40)), "one way is enough")
        assertContains(asked(RegionAt(call, 40, "window")).single(), "option 1 of question 2 cannot be given")
    }

    @Test
    fun whatThePhoneWouldLeaveOutWithoutAWordIsSaidHere() {
        val said = faults(pack = MediaSample.pack(place = MediaSample.room("crate"))).first()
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
        assertEquals("s1.e3: image photo is still a placeholder.", faults(pack = release).first())
    }

    @Test
    fun theTableOfTheDocumentIsTheTableOfTheCode() {
        val page = Files.readString(Fixtures.repoRoot().resolve("docs/budgets.md"))
        for (limit in MediaLimit.entries) assertContains(page, "| ${limit.label} | ${kilobytes(limit.bytes)} |")
    }
}
