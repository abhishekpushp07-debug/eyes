package studio.engine.phone

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.junit.Test
import studio.engine.MemoryFileSpace
import studio.engine.SamplePacks
import studio.engine.SaveRig
import studio.engine.director.Pace
import studio.engine.query.GalleryPictures
import studio.engine.query.GalleryView
import studio.engine.query.selectors
import studio.engine.sample
import studio.engine.save.AtomicStore
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.vm.evidenceId
import studio.engine.world.Item
import studio.engine.world.PlayerPin
import studio.kernel.AppId
import studio.kernel.AssetId
import studio.kernel.ThreadId
import studio.script.model.ir.AssetRef
import studio.script.model.ir.Body
import studio.script.model.ir.DetailTarget
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.script.model.story.Photo
import studio.script.model.story.PhotoTable
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** What the player has kept stays his: after a restart, and when the phone it came from has lost it. */
@Suppress("MagicNumber") // Minutes, days and rows of the practice story.
internal class KeptThingsTest {
    private val sample = ExamSample
    private val made = Input.Submit(0, DetailTarget(AssetId("gate"), "made"))
    private val code = Input.Submit(1, Target.Text("1407"))

    /** Kept picture and open board of one pin, as the board reads them. */
    private data class Kept(
        val saved: List<PlayerPin>,
        val label: String?,
        val image: String?,
        val rows: List<String>,
    )

    private inner class Play(
        private val rig: SaveRig,
    ) {
        val session: TitleSession = rig.open()

        init {
            session.intent(Intent.SetPace(Pace.INSTANT))
            rig.goOn(session)
        }

        fun play(input: Input) {
            session.intent(Intent.Play(input))
            rig.time.advance(0)
            assertNull(session.state.value.lastRejection)
            rig.goOn(session)
        }

        fun rows(thread: ThreadId): List<Item.Bubble> =
            session.state.value.view
                .items(OpContext.InThread(thread))
                .filterIsInstance<Item.Bubble>()

        fun open(pin: PlayerPin): Kept {
            val selectors = session.selectors
            var saved: List<PlayerPin>? = null
            rig.time.scope.launch {
                saved =
                    selectors.pins
                        .first()
                        .saved
                        .toList()
            }
            rig.time.advance(0)
            val origin = selectors.pinOrigin(pin.evidenceId)
            val around = rows(pin.thread).filter { it.seq in pin.seq - 2..pin.seq + 2 }
            return Kept(assertNotNull(saved), origin?.label, origin?.image?.id, around.map(Item.Bubble::toString))
        }

        fun gallery(): GalleryView {
            val frame = session.state.value
            return GalleryPictures(sample.contents(frame), assertNotNull(frame.view.pack)).view()
        }

        fun close() = rig.close(session)
    }

    /** The picture itself in its message, not only the word for one. */
    private fun Op.Say.shown(): Op.Say =
        if (body is Body.Media) copy(body = Body.Media("photo", assets = listOf(sample.picture.id))) else this

    /** What comes after the phone has gone back comes on the next day. */
    private fun Op.Say.later(): Op.Say = copy(at = at?.let { if (it > sample.at(600)) it + DAY else it })

    private fun play(
        title: TitlePack,
        day: EpisodePack,
        road: (SaveRig) -> Unit,
    ) = SaveRig(AtomicStore(MemoryFileSpace()), title.manifest.id, SamplePacks { _, _ -> title to day }).use(road)

    /**
     * Thrown away thirty days ago, so this is its last day. The spare phone goes back, and next morning it has forgotten
     * the picture: it lies neither in the bin nor, because a message brought it once, among the others.
     */
    @Test
    fun aKeptPictureOutlivesItsDaysInTheBin() {
        val thrown = Photo(sample.picture.id, sample.spare, deleted = sample.at(500) + -30 * DAY)
        val art = AssetRef(sample.picture.id.value, "image", placeholder = false, op = 5)
        val today = sample.episode(photos = PhotoTable(emptyList(), listOf(thrown)), art = listOf(art))
        val story =
            with(today) {
                val ops = ops.map { op -> if (op is Op.Say) op.shown().later() else op }
                EpisodePack(header, ops, interactions, direction = direction).withTables(tables)
            }
        play(sample.title, story) { rig ->
            val before = Play(rig)
            val row = before.rows(sample.chat.id).single { it.body is Body.Media }
            assertEquals(listOf(0), before.gallery().bin.map { it.daysLeft })
            before.play(Input.SavePin(sample.chat.id, row.seq))
            val pin = PlayerPin(sample.chat.id, row.seq, 1)
            val kept = before.open(pin)
            assertEquals(listOf(pin) to sample.picture.id.value, kept.saved to kept.image)
            before.play(Input.Choose(0, 0))
            assertEquals(emptyList(), before.gallery().run { bin + pictures })
            assertEquals(kept, before.open(pin))
            before.close()
            val after = Play(rig)
            assertEquals(emptyList(), after.gallery().run { bin + pictures })
            assertEquals(kept, after.open(pin))
        }
    }

    @Test
    fun aLineKeptInTheOldChatStandsBetweenItsNeighboursAfterARestart() =
        sample("p58").let { (title, day) ->
            play(title, day) { rig ->
                val thread = ThreadId("found-year")
                val before = Play(rig)
                before.play(made)
                before.play(code)
                before.session.intent(Intent.Focus(OpContext.InApp(AppId("files"))))
                rig.time.advance(0)
                val row = before.rows(thread)[700]
                before.play(Input.SavePin(thread, row.seq))
                val pin = PlayerPin(thread, row.seq, 1)
                val kept = before.open(pin)
                assertEquals(listOf(pin), kept.saved)
                assertEquals(5, kept.rows.size)
                assertNotNull(kept.label)
                before.close()
                assertEquals(kept, Play(rig).open(pin))
            }
        }

    private companion object {
        const val DAY = 1_440L
    }
}
