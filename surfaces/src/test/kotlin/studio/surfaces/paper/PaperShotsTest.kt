package studio.surfaces.paper

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.Words
import studio.script.model.story.TypeHabits
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class PaperShotsTest {
    @Test
    fun theOtherHalf() {
        val desk = PaperSample.desk(PaperSample.torn)
        val mine = checkNotNull(PaperSample.torn.held.torn)
        val sat =
            TornFit(
                mine,
                checkNotNull(
                    PaperSample.torn.others
                        .last()
                        .torn,
                ),
            ).laid()
        val stranger =
            TornFit(
                mine,
                checkNotNull(
                    PaperSample.torn.others
                        .first()
                        .torn,
                ),
            ).laid()
        shots("paper-torn-tray") { desk.tornSurface(mine) }
        shots("paper-torn-dropped", large = true) { desk.tornSurface(mine, TornOpening("near")) }
        shots("paper-torn-light") { desk.tornSurface(mine, TornOpening("far", stranger)) }
        shots("paper-torn-closed") { desk.tornSurface(mine, TornOpening("near", sat)) }
        val upright = PaperSample.desk(PaperSample.upright())
        val left = checkNotNull(upright.question.held.torn)
        shots("paper-torn-upright") { upright.tornSurface(left, TornOpening("near")) }
        shots("paper-torn-upright-closed") { upright.tornSurface(left, TornOpening("near", TornPose.CLOSED)) }
    }

    @Test
    fun foldedForOneEnvelope() {
        val desk = PaperSample.desk(PaperSample.folded)
        val folds = checkNotNull(PaperSample.folded.held.folds)
        val creases = folds.across.indices.map { Crease(true, it) }
        val packet = FoldPose(creases.toSet())
        shots("paper-fold-open") { desk.foldSurface(folds) }
        shots("paper-fold-one") { desk.foldSurface(folds, FoldOpening(pose = FoldPose(setOf(creases.last())))) }
        shots("paper-fold-packet") { desk.foldSurface(folds, FoldOpening("long", packet)) }
        shot("paper-fold-half") {
            desk.foldSurface(folds, FoldOpening("long", FoldPose(setOf(creases.last())), pushed = true))
        }
        shots("paper-fold-in") { desk.foldSurface(folds, FoldOpening("long", packet, pushed = true)) }
        shots("paper-fold-out", large = true) { desk.foldSurface(folds, FoldOpening("small", packet, pushed = true)) }
    }

    @Test
    fun foldedBothWays() {
        val desk = PaperSample.desk(PaperSample.crossed)
        val folds = checkNotNull(PaperSample.crossed.held.folds)
        val creases = FoldedSheet(PaperSample.crossed.held.size, folds).creases
        shot("paper-fold-crossed") { desk.foldSurface(folds, FoldOpening(pose = FoldPose(setOf(creases.first())))) }
        shot("paper-fold-crossed-packet") { desk.foldSurface(folds, FoldOpening("small", FoldPose(creases.toSet()))) }
    }

    @Test
    fun theCoveredWord() {
        val desk = PaperSample.desk(PaperSample.covered)
        shots("paper-bar") { desk.barSurface(BarChoice(bar = "bar-1")) }
        shots("paper-bar-fits") { desk.barSurface(BarChoice(bar = "bar-1", word = "norton")) }
        shots("paper-bar-long", large = true) { desk.barSurface(BarChoice(bar = "bar-1", word = "weatherby")) }
        shots("paper-bar-copies") { PaperSample.desk(PaperSample.copies).barSurface(BarChoice(LATER, "bar-2")) }
    }

    @Test
    fun aCoveredWordInHindi() {
        val desk = PaperSample.desk(PaperSample.hindi)
        shot("paper-bar-hindi", tag = "hi") { desk.barSurface(BarChoice(bar = "bar-1", word = "long")) }
    }

    @Test
    fun oneMachineOrTwo() {
        val desk = PaperSample.desk(PaperSample.machines)
        shots("paper-machine") { desk.machineSurface() }
        shots("paper-machine-sinks", large = true) { desk.machineSurface(KEPT) }
        shots("paper-machine-margin") { desk.machineSurface(listOf(TypeHabits.MARGIN)) }
        val gap = listOf(TypeHabits.LEADING)
        val close = TypeHabits(leading = SINGLE, afterStop = STOP)
        val wide = TypeHabits(leading = DOUBLE, afterStop = STOP)
        val large = ShotConfig.PhoneSmall.copy(fontScale = LARGE)
        shot("paper-machine-gap") { PaperSample.desk(PaperSample.machines(close, wide)).machineSurface(gap) }
        shot("paper-machine-gap", large) { PaperSample.desk(PaperSample.machines(close, wide)).machineSurface(gap) }
        shot("paper-machine-gap-none") {
            PaperSample.desk(PaperSample.machines(close, wide, PaperSample.letter.take(LATER))).machineSurface(gap)
        }
    }

    private companion object {
        const val LATER = 1
        const val LARGE = 1.5f
        const val SINGLE = 100
        const val DOUBLE = 200
        const val STOP = 2
        val KEPT = listOf(TypeHabits.MARGIN, TypeHabits.LEADING, TypeHabits.SINKS)
    }

    private fun shots(
        name: String,
        large: Boolean = false,
        content: @Composable () -> Unit,
    ) {
        val plain = listOf(ShotConfig.PhoneSmall, ShotConfig.PhoneTall.copy(dark = true))
        for (screen in if (large) plain + ShotConfig.PhoneSmall.copy(fontScale = LARGE) else plain) {
            shot(name, screen, content = content)
        }
    }

    private fun shot(
        name: String,
        screen: ShotConfig = ShotConfig.PhoneSmall,
        tag: String = "en",
        content: @Composable () -> Unit,
    ) = Shot.capture(name, screen) {
        CompositionLocalProvider(LocalStudioLexicon provides Words.of(tag)) {
            StudioTheme(dark = screen.dark, reduceMotion = true) { content() }
        }
    }
}
