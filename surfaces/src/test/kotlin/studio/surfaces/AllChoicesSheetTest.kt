package studio.surfaces

import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.CoroutineDispatcher
import studio.engine.director.DirectorMode
import studio.engine.director.Pace
import studio.engine.query.InteractionView
import studio.engine.query.OptionView
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.engine.world.Carry
import studio.engine.world.World
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.PagePart
import studio.script.model.pack.PackCodec
import studio.script.model.pack.TitlePack
import studio.testkit.Fixtures
import studio.testkit.VirtualDirector
import studio.ui.phone.plugin.SurfaceHost
import java.util.Random
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private typealias SheetTime = VirtualDirector<TitleSession, SessionState>

internal class AllChoicesSheetTest {
    private val id = Fixtures.read("script/model/src/test/fixtures/catalog-ids.txt").lineSequence().first()
    private val title = checkNotNull(TitlePack.decode(Fixtures.bytes("build/titles/$id/title.pack")).getOrNull())
    private val packs =
        (FIRST..EPISODES).map { n ->
            val bytes = Fixtures.bytes("script/compiler/build/fixtures/engine-level-zero/e$n.pack")
            checkNotNull(PackCodec.V1.decode(bytes).getOrNull())
        }

    @Test
    fun firstRightAndSeededSessionsFinishAndEveryAuthoredBranchHasASheet() {
        val expected = packs.flatMap { pack -> pack.interactions.indices.map { pack.header.episode to it } }.toSet()
        assertEquals(TOTAL, expected.size)
        val direct = journey(null)
        assertEquals(direct.size, direct.toSet().size)
        assertEquals(FIRST_RIGHT_COUNTS, packs.map { p -> direct.count { it.first == p.header.episode } })
        val seeded = journey(Random(SEED))
        val seen = (direct + seeded).toMutableSet()
        // Some questions are mutually exclusive. Exercise their actual branch in a fresh session.
        for (seed in FIRST..MAX_DETOURS) {
            if (seen == expected) break
            seen.addAll(journey(Random(seed.toLong())))
        }
        assertEquals(SEEDED_ATTEMPTS, seeded.size)
        assertEquals(expected, seen)
        System.out.appendLine("Choices first=${direct.size} seeded=${seeded.size} unique=${seen.size}")
    }

    private fun journey(random: Random?): List<Pair<Int, Int>> {
        val selections = mutableListOf<Pair<Int, Int>>()
        var carry = Carry()
        for (pack in packs) {
            val route = SheetRoute(pack, random)
            val clock =
                SheetTime(
                    { scope, time ->
                        val queue = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                        TitleSession(scope, title, pack, time, carry = carry, dispatcher = queue)
                    },
                    { it.state },
                )
            clock.use { session ->
                carry = route.run(session, World.start(title, pack, carry))
                selections.addAll(route.selections)
            }
        }
        return selections
    }

    private companion object {
        const val TOTAL = 90
        const val SEEDED_ATTEMPTS = 102
        const val EPISODES = 6
        const val SEED = 2019L
        const val MAX_DETOURS = 12
        val FIRST_RIGHT_COUNTS =
            listOf(EPISODE_ONE, EPISODE_TWO, EPISODE_THREE, EPISODE_FOUR, EPISODE_FIVE, EPISODE_SIX)
    }
}

private class SheetRoute(
    private val pack: EpisodePack,
    private val random: Random?,
) {
    val selections = mutableListOf<Pair<Int, Int>>()

    fun run(
        session: SheetTime,
        start: World,
    ): Carry {
        val host = session.director
        host.intent(Intent.SetPace(Pace.INSTANT))
        host.intent(Intent.Unlock())
        var reference = Vm.run(pack, start)
        repeat(MAX_INPUTS) {
            val published = session.settle()
            val before = reference.world
            assertEquals(before.seq, published.view.revealed)
            if (reference.block == Block.Ended) {
                assertEquals(SessionStatus.EPISODE_ENDED, published.status)
                assertEquals(selections.size, checkNotNull(before.result).stats.choices)
                return checkNotNull(before.result).carry
            }
            val input = next(reference, published.interaction)
            reference = checkNotNull(Vm.apply(pack, before, input).getOrNull())
            check(reference.world !== before && reference.block != Block.Faulted)
            host.intent(Intent.Play(input))
        }
        error("Exceeded the episode input bound")
    }

    private fun next(
        step: Step,
        visible: InteractionView?,
    ): Input {
        val pending = step.world.pending
        pending.offers.keys
            .firstOrNull()
            ?.let { return Input.PinIt(it) }
        val index = pending.optional.firstOrNull() ?: (step.block as? Block.NeedsChoice)?.interaction
        if (index != null) return select(step, visible, index)
        return when (val block = step.block) {
            Block.NeedsSend -> {
                Input.Send
            }

            is Block.NeedsPage -> {
                val page = pack.pages[block.page]
                val blanks = page.lines.flatten().filterIsInstance<PagePart.Blank>()
                Input.Fill(block.page, blanks.map { page.bank.indexOf(it.answer) })
            }

            else -> {
                error("No answer for pending action")
            }
        }
    }

    private fun select(
        step: Step,
        visible: InteractionView?,
        index: Int,
    ): Input.Choose {
        val pending = step.world.pending
        val view = checkNotNull(visible)
        assertEquals(index, view.index)
        val options = pack.interactions[index].options
        val tried = pending.attempt(index).tried
        val choices = options.indices.filterNot { it in tried }
        val picked =
            random?.let { choices[it.nextInt(choices.size)] }
                ?: choices.firstOrNull { options[it].result == ChoiceResult.RIGHT }
                ?: choices.first { options[it].result == ChoiceResult.PARTIAL }
        val rows = options.mapIndexed { n, option -> OptionView(n, option.label, n in tried) }
        // The test flag forces a list for proofs. Only the projected label, index and tried bit cross this seam.
        val forced = if (view.options.isEmpty()) view.copy(options = rows.toPersistentList()) else view
        assertEquals(rows, forced.options)
        selections.add(pack.header.episode to index)
        return press(forced, picked)
    }

    private fun press(
        view: InteractionView,
        picked: Int,
    ): Input.Choose {
        val issued = mutableListOf<Input.Choose>()
        val host =
            object : SurfaceHost<Nothing> {
                override fun choose(optionIndex: Int) {
                    issued.add(Input.Choose(view.index, view.options[optionIndex].index))
                }

                override fun submit(target: Nothing): Nothing = error("Unexpected submit")

                override fun dismiss(): Nothing = error("Unexpected dismissal")
            }
        val sheet = checkNotNull(MountedCard.bind(view, host, emptySet()))
        assertEquals(view.prompt, sheet.prompt.text)
        assertEquals(
            view.options.filterNot { it.tried }.map { it.label },
            sheet.rows.filter { it.enabled }.map { it.text },
        )
        assertTrue(sheet.rows.any { it.enabled })
        sheet.choose(view.options.indexOfFirst { it.index == picked })
        return issued.single()
    }

    private fun SheetTime.settle(): SessionState {
        repeat(MAX_INPUTS) {
            advanceUntilIdle()
            val state = director.state.value
            check(state.lastRejection == null && state.status != SessionStatus.FAULTED)
            val panel = state.director
            when {
                state.status == SessionStatus.EPISODE_ENDED -> return state
                panel.locked -> director.intent(Intent.Unlock(panel.notices.lastOrNull()))
                panel.mode == DirectorMode.WAITING_FOCUS -> director.intent(Intent.Focus(panel.notices.last().context))
                panel.mode == DirectorMode.IDLE -> return state
                else -> error("Session failed to settle")
            }
        }
        error("Exceeded the navigation bound")
    }

    private companion object {
        const val MAX_INPUTS = 512
    }
}

private const val FIRST = 1
private const val EPISODE_ONE = 17
private const val EPISODE_TWO = 14
private const val EPISODE_THREE = 15
private const val EPISODE_FOUR = 15
private const val EPISODE_FIVE = 9
private const val EPISODE_SIX = 12
