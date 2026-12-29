package studio.engine.query

import kotlinx.collections.immutable.persistentListOf
import studio.engine.director.RevealedWorld
import studio.engine.perform
import studio.engine.phone.ExamSample
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.vm.Input
import studio.engine.vm.StoryRows
import studio.kernel.AssetId
import studio.kernel.PhoneId
import studio.kernel.SeasonId
import studio.script.model.ir.AssetRef
import studio.script.model.ir.PictureDetails
import studio.script.model.story.LockDef
import studio.script.model.story.Photo
import studio.script.model.story.PhotoTable
import studio.script.model.story.PictureFacts
import studio.script.model.story.StoryLine
import studio.testkit.Bench
import kotlin.system.measureNanoTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The sample shows two rows of the spare phone from nine on: a line and a picture. */
@Suppress("MagicNumber") // Minutes, counts and operations of the sample, written where they are read.
internal class GalleryViewTest {
    private val sample = ExamSample
    private val trip = PhotoTable.Album("trip", "Trip", sample.spare)
    private val later = PhotoTable.Album("later", "Later", sample.spare)

    private fun photo(
        id: String,
        album: String? = null,
        after: Int? = null,
    ) = Photo(AssetId(id), sample.spare, album, at = after?.let { StoryLine(SeasonId("s1"), 1, it) })

    private fun table(
        vararg photos: Photo,
        albums: List<PhotoTable.Album> = emptyList(),
        made: Map<String, Int> = emptyMap(),
    ) = PhotoTable(
        albums,
        photos.map { row -> row.copy(made = made[row.asset.value]?.let(sample::at)) },
    ).also { assertEquals(emptyList(), it.faults()) }

    private fun gallery(
        table: PhotoTable?,
        lock: LockDef? = null,
        phone: PhoneId = sample.spare,
        change: (SessionState) -> SessionState = { it },
    ): GalleryView {
        val pack = sample.episode(photos = table, lock = lock)
        return sample.open(pack).use { time ->
            GalleryPictures(sample.contents(change(time.director.state.value), phone), pack).view()
        }
    }

    /** The same world while its last rows are still on their way to the screen. */
    private fun RevealedWorld.before(rows: Int): RevealedWorld {
        val story = StoryRows.Builder()
        val all = raw.threads.values.flatMap { it.items } + raw.timelines.values.flatten()
        for (item in all.filter { it.seq > 0 }.sortedBy { it.seq }) {
            val operation = pcOf(item.seq)?.also(story::play)
            story.row(item, operation)
        }
        return RevealedWorld(raw, revealed - rows, pack, story.build())
    }

    private fun List<GalleryView.Picture>.names() = map { it.cover.asset.value }

    @Test
    fun theNewestIsFirstAndAnUnknownDayGoesByItsArrival() {
        val rows = arrayOf(photo("old"), photo("nobody-knows"), photo("new"), photo("came", after = 4))
        val view = gallery(table(*rows, made = mapOf("old" to 100, "new" to 700)))
        assertEquals(listOf("new", "photo-one", "came", "old", "nobody-knows"), view.pictures.names())
        assertEquals(listOf(700, 542, 541, 100).map(sample::at) + null, view.pictures.map { it.at })
    }

    @Test
    fun aPictureOneRowAheadIsNowhere() {
        val rows = arrayOf(photo("here", "trip"), photo("next", "later", after = 9), photo("with-line", after = 4))
        val table = table(*rows, albums = listOf(trip, later))
        val view = gallery(table)
        assertEquals(listOf("photo-one", "with-line", "here"), view.pictures.names())
        assertEquals(listOf(GalleryView.Album("trip", "Trip", 1, view.pictures.last().cover)), view.albums)
        assertTrue("next" !in view.toString())

        fun back(rows: Int) = gallery(table) { it.copy(view = it.view.before(rows)) }
        assertEquals(listOf("with-line", "here"), back(1).pictures.names())
        assertEquals(listOf("here"), back(2).pictures.names())
    }

    @Test
    fun aPictureInAMessageAndInTheTableIsOnePicture() {
        val facts = mapOf("photo-one" to 300)
        val listed = gallery(table(photo("photo-one", "trip"), albums = listOf(trip), made = facts)).pictures.single()
        assertEquals("trip", listed.album)
        assertEquals(sample.chat.id, listed.senders.single().thread)
        assertEquals(PictureFacts(made = sample.at(300), sent = sample.at(542)), listed.cover.facts)
        assertEquals(sample.at(300), listed.at)
    }

    @Test
    fun aPictureThatCameTwiceIsOneWithTwoSendersAndTheFactsOfTheFirst() {
        val twice = listOf(5, 7).map { AssetRef("photo-one", "image", placeholder = true, op = it) }
        for (photos in listOf(null, table(photo("photo-one")))) {
            val pack = sample.episode(photos = photos, art = twice, again = true)
            sample.open(pack).use { time ->
                val picture = GalleryPictures(sample.contents(time.director.state.value), pack).view().pictures.single()
                assertEquals(listOf(sample.chat.id, sample.group.id), picture.senders.map { it.thread })
                assertEquals(sample.at(542), picture.cover.facts.sent)
            }
        }
    }

    @Test
    fun aBurstIsOnePictureAndWhatWasThrownAwayLiesInTheBin() {
        val burst = (1..3).map { photo("run-$it").copy(burst = "run") }
        val gone = photo("gone").copy(deleted = sample.at(500))
        val soon = photo("still-here").copy(deleted = sample.at(900))
        val rows = (burst + gone + soon).toTypedArray()
        val view = gallery(table(*rows, made = mapOf("run-1" to 1, "run-3" to 3)))
        val one = view.pictures.single { it.frames.size == 3 }
        assertEquals(listOf("run-1", "run-2", "run-3"), one.frames.map { it.asset.value })
        assertEquals(sample.at(3), one.at)
        assertEquals(listOf<Any?>("gone" to 30), view.bin.map { it.cover.asset.value to it.daysLeft })
        assertTrue("still-here" in view.pictures.names())
    }

    @Test
    fun aLockedAlbumSaysItsNameOnly() {
        val table = table(photo("inside", "trip"), photo("outside"), albums = listOf(trip))
        val view = gallery(table, sample.lock(before = LockDef.Door.Album("trip")))
        assertEquals(listOf("photo-one", "outside"), view.pictures.names())
        assertEquals(GalleryView.Album("trip", "Trip", null, null), view.albums.single())
        assertTrue(view.albums.single().locked)
        assertTrue("inside" !in view.toString())
    }

    @Test
    fun whatWasThrownAwayFromALockedAlbumLiesInTheBinWhenTheLockIsOpen() {
        val secret = photo("secret", "trip").copy(deleted = sample.at(500))
        val table = table(secret, photo("inside", "trip"), albums = listOf(trip))
        val pack = sample.episode(photos = table, lock = sample.lock(before = LockDef.Door.Album("trip")))
        sample.open(pack).use { time ->
            fun view() = GalleryPictures(sample.contents(time.director.state.value, sample.spare), pack).view()
            assertEquals(emptyList(), view().bin.names())
            time.perform(Intent.Play(Input.Choose(0, 0)))
            assertEquals(listOf("secret"), view().bin.names())
            assertEquals(1, view().albums.single().count)
        }
    }

    /** It says not even that there is an album, or how many days a picture has left. */
    @Test
    fun aLockedPhoneGivesOutNothingUntilItIsOpen() {
        val rows = arrayOf(photo("thrown").copy(deleted = sample.at(500)), photo("inside", "trip"), photo("outside"))
        val pack = sample.episode(photos = table(*rows, albums = listOf(trip)), lock = sample.lock())
        sample.open(pack).use { time ->
            fun view() = GalleryPictures(sample.contents(time.director.state.value, sample.spare), pack).view()
            assertEquals(GalleryView(sample.spare, persistentListOf(), persistentListOf(), persistentListOf()), view())
            time.perform(Intent.Play(Input.Choose(0, 0)))
            assertEquals(listOf("photo-one", "inside", "outside"), view().pictures.names())
            assertEquals(listOf(1, 1), listOf(view().albums.single().count, view().bin.size))
        }
    }

    @Test
    fun theSessionShowsThePhoneInTheHandAndNoPageThatIsGone() {
        val both = table(photo("mine").copy(phone = sample.own), photo("yours"))
        sample.open(sample.episode(photos = both)).use { time ->
            val session = time.director
            val before = session.state.value
            assertEquals(listOf("photo-one", "yours"), session.gallery(before, sample.title)?.pictures?.names())
            time.perform(Intent.Play(Input.Choose(0, 0)))
            assertNull(session.gallery(before, sample.title))
            assertEquals(listOf("mine"), session.gallery(session.state.value, sample.title)?.pictures?.names())
        }
    }

    @Test
    fun anotherPhoneHasItsOwnPictures() {
        val mine = table(photo("mine").copy(phone = sample.own))
        assertEquals(listOf("mine"), gallery(mine, phone = sample.own).pictures.names())
        assertEquals(listOf("photo-one"), gallery(mine).pictures.names())
        assertEquals(listOf("photo-one"), gallery(null).pictures.names())
    }

    @Test
    fun theFactsOfAPictureAreTheSameEverywhere() {
        val details = PictureDetails(device = "Shutter 3")
        val art = AssetRef("loose", "image", placeholder = true, details = details)
        val pack = sample.episode(photos = table(photo("listed"), made = mapOf("listed" to 10)))
        val came = sample.at(20)
        assertEquals(PictureFacts(sent = came, device = "Shutter 3"), pack.pictureFacts(art, came))
        assertEquals(PictureFacts(device = "Shutter 3"), pack.pictureFacts(art, null))
        assertEquals(PictureFacts(sent = came), pack.pictureFacts(art.copy(details = null), came))
        assertEquals(PictureFacts(made = sample.at(10), sent = came), pack.pictureFacts(art.copy(id = "listed"), came))
    }

    /** The first look of the evening is the one that he waits for, so the limit holds for it too, and each photo has its file. */
    @Test
    fun twoThousandPhotosAreReadyInTime() {
        val rows = Array(2_000) { photo("photo-$it", if (it % 3 == 0) "trip" else null, if (it % 7 == 0) 4 else null) }
        val made = rows.withIndex().associate { (index, row) -> row.asset.value to index % 500 }
        val sent = AssetRef(sample.picture.id.value, "image", placeholder = true, op = 5)
        val art = rows.map { AssetRef(it.asset.value, "image", placeholder = true) } + sent
        val pack = sample.episode(photos = table(*rows, albums = listOf(trip), made = made), art = art)
        sample.open(pack).use { time ->
            val frame = time.director.state.value

            fun spent(work: () -> Unit) = measureNanoTime(work) / 1_000_000.0
            val read =
                spent {
                    assertEquals(
                        2_000,
                        PhotoTable.TABLE
                            .of(pack)
                            ?.photos
                            ?.size,
                    )
                }
            var size = 0

            fun look() {
                size = GalleryPictures(sample.contents(frame), pack).view().pictures.size
            }
            val first = Bench.ownMedianMs(warmup = 0, runs = 1, ::look)
            val runs = List(5) { spent(::look).also { assertEquals(2_001, size) } }
            System.out.appendLine(
                "\n2,000 photos: table read once in $read ms, first look $first ms, then in ms: $runs",
            )
            assertTrue(first < 50, "$first")
            assertTrue(runs.sorted()[2] < 50, "$runs")
        }
    }
}
