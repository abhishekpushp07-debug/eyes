package studio.engine.query

import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import studio.engine.director.Pace
import studio.engine.perform
import studio.engine.phone.ExamSample
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.kernel.AssetId
import studio.script.model.ir.DetailTarget
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.story.Photo
import studio.script.model.story.PhotoTable
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@Suppress("MagicNumber") // How many moments there were at least, minutes and days.
internal class GallerySessionTest {
    private val sample = ExamSample

    @Test
    fun picturesAreReadOnceWhileOnlyTheDirectorMoves() {
        sample.open(sample.episode()).use { time ->
            val session = time.director
            val moments = mutableListOf<SessionState>()
            val reads = mutableListOf<SessionState>()
            val seen =
                time.scope.launch {
                    session.state
                        .onEach(
                            moments::add,
                        ).eachChangeOfPictures(reads::add)
                        .collect()
                }
            time.advanceUntilIdle()
            for (pace in listOf(Pace.NORMAL, Pace.INSTANT, Pace.NORMAL)) time.perform(Intent.SetPace(pace))
            time.perform(Intent.Look(session.state.value.playback, sample.chat))
            seen.cancel()
            assertTrue(moments.size > reads.size + 2, "${moments.size} moments")
            assertEquals(1, reads.size)
        }
    }

    @Test
    fun theHandDecidesWhosePicturesTheyAre() {
        sample.open(sample.episode()).use { time ->
            val frame = time.director.state.value
            val view = checkNotNull(frame.gallery(sample.title))
            assertEquals(sample.spare, view.phone)
            assertEquals(GalleryPictures(sample.contents(frame), checkNotNull(frame.view.pack)).view(), view)
        }
    }

    @Test
    fun theBinCountsWholeDaysAtTheClockOfTheFrame() {
        fun thrown(
            id: String,
            days: Int,
        ) = Photo(AssetId(id), sample.spare, deleted = sample.at(500) + -days * 1_440L)
        val days = mapOf("now" to 0, "next" to 29, "last" to 30, "gone" to 31)
        val table = PhotoTable(emptyList(), days.map { (id, ago) -> thrown(id, ago) })
        sample.open(sample.episode(photos = table)).use { time ->
            val bin =
                checkNotNull(
                    time.director.state.value
                        .gallery(sample.title),
                ).bin
            assertEquals(
                mapOf("now" to 30, "next" to 1, "last" to 0),
                bin.associate {
                    it.cover.asset.value to
                        it.daysLeft
                },
            )
        }
    }

    @Test
    fun aQuestionTellsWhatKindOfThingInAPictureAnswersIt() {
        val picture = sample.picture.id

        fun kinds(target: Target): InteractionView.FileAnswers {
            val option = OptionDef("This", targets = listOf(target))
            val question = InteractionDef(Presentation.TOOL, "card", Resolution.COMMIT, "Which?", null, listOf(option))
            val pack = with(sample.episode()) { EpisodePack(header, ops, listOf(question, interactions.last())) }
            return sample.open(pack).use { time -> checkNotNull(time.director.fileAnswers(time.director.state.value)) }
        }
        assertEquals(listOf(true, false), kinds(Target.Hotspot(picture, "clock")).run { listOf(region, detail) })
        assertEquals(listOf(false, true), kinds(DetailTarget(picture, "made")).run { listOf(region, detail) })
        assertEquals(listOf(false, false), kinds(sample.picture).run { listOf(region, detail) })
    }
}
