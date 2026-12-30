package studio.sim

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.engine.world.Carry
import studio.engine.world.World
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.PhoneId
import studio.kernel.Rng
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.TitleManifest
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.script.model.story.Exam
import studio.script.model.story.ExamTable
import studio.script.model.story.LockDef
import studio.script.model.story.LockPad
import studio.script.model.story.LockTable
import studio.script.model.story.StoryLine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** An episode with one locked phone, played by the robot in each of the ways a player can leave the lock. */
@Suppress("MagicNumber") // A made-up code, its place in the episode and the size of the campaign.
internal class ExamMovesTest {
    private val sender = Contact(ContactId("caller"), "Caller")
    private val player = Contact(ContactId("self"), "ME", kind = ContactKind.ME)
    private val thread = ThreadId("caller")
    private val manifest = TitleManifest(TitleId("demo"), "Demo", 1, 1, seasons = emptyList())
    private val chat =
        ThreadDef(thread, "Caller", ThreadKind.CHAT, "Caller", AppId("messages"), listOf(player.id, sender.id))
    private val title =
        TitlePack(
            manifest = manifest,
            cast = Cast(listOf(player, sender), listOf(chat)),
            lexicon = emptyMap(),
            catalog = CatalogEntry.from(manifest),
            places = emptyMap(),
            assets = emptyMap(),
            release = false,
        )
    private val pack = episode()
    private val waiting = Vm.run(pack, World.start(title, pack))
    private val miss = Input.Submit(0, ThreadId("unknown"), 0)

    private fun episode(vararg fields: Pair<String, Int> = arrayOf("onTimeout" to 2)): EpisodePack {
        val phone = PhoneId("spare")
        val reasons =
            listOf(
                OptionDef("Down the middle", targets = listOf(Target.Text("2580"))),
                OptionDef("Four times one", result = ChoiceResult.WRONG, targets = listOf(Target.Text("1111"))),
                OptionDef("Give it back", result = ChoiceResult.WRONG),
            )
        val lock =
            LockDef(
                "glass",
                LockPad(LockPad.Kind.DIGITS, 4, emptyList()),
                4,
                LockDef.Door.Phone(phone),
                StoryLine(SeasonId("s1"), 1, 2),
            )
        val question = InteractionDef(Presentation.TOOL, "unlock", Resolution.COMMIT, "What opens it?", null, reasons)
        val ops =
            listOf(
                Op.Enter(OpContext.InThread(thread)),
                Op.Say(sender.id, Body.Text("Can you open this?")),
                Op.Ask(0),
                Op.Say(sender.id, Body.Text("Thank you")),
                Op.Lock("End", true),
            )
        val header = PackHeader(manifest.id, SeasonId("s1"), 1, "One", StoryDate(2024, 5, 1), "One")
        val direction = mapOf("choice.2" to JsonObject(fields.associate { it.first to JsonPrimitive(it.second) }))
        val shown =
            mapOf(
                ExamTable.TABLE.name to ExamTable.TABLE.encode(ExamTable(listOf(Exam(phone, 20)))),
                LockTable.TABLE.name to LockTable.TABLE.encode(LockTable(listOf(lock))),
            )
        return EpisodePack(header, ops, listOf(question), direction = direction).withTables(emptyMap(), shown)
    }

    private fun play(
        policy: Policy<Input>,
        seed: Long = 1,
    ): RunTrace<Step, Input> {
        val robot =
            Bot<Step, Input>(
                terminal = { if (it.block == Block.Ended) Stop.ENDED else null },
                valid = { step, rng -> VmMoves.valid(pack, step, rng) },
                apply = { step, input, _ -> Vm.apply(pack, step.world, input).getOrNull() },
            )
        return robot.play(waiting, policy, Rng(seed))
    }

    @Test
    fun theLockCanBeOpenedMissedOrLeft() {
        val answers = VmMoves.valid(pack, waiting, Rng(1))
        val opened = answers.single { it.right == true && it.kind == MoveKind.TARGET }.input
        val wrong = answers.single { it.right == false && it.kind == MoveKind.TARGET && it.key != null }.input
        val roads =
            mapOf(
                listOf(opened) to 0,
                listOf(miss, miss, miss, opened) to 0,
                listOf(miss, miss, miss, wrong) to 1,
                listOf(Input.Timeout(0)) to 2,
            )
        for ((road, option) in roads) {
            val run = play(Scripted(road))
            assertEquals(Stop.ENDED, run.stop)
            val attempt =
                run.world.world.pending
                    .attempt(0)
            assertEquals(setOf(option), attempt.tried)
            assertEquals(road.count { it == miss }, attempt.misses)
        }
    }

    @Test
    fun everyRobotReachesTheEnd() {
        val runs = 1_000
        val policies = listOf(FirstRight<Input>(), WrongFirst(), Random(), Cautious())
        val left =
            policies.associate { policy ->
                val ends = (1L..runs).map { play(policy, it) }
                assertEquals(setOf(Stop.ENDED), ends.map { it.stop }.toSet())
                policy::class.simpleName to ends.count { it.journal.last() == Input.Timeout(0) }
            }
        System.out.appendLine("\ngiven back unanswered in $runs runs: $left")
        assertEquals(0, left["FirstRight"])
    }

    /** Nobody names the source here. A run of the practice story knows it, and no other title draws anything new. */
    @Test
    fun aSeasonLetsTheMinutesRunOutAtTimes() {
        val season = LocalSimulation.load("p58")
        val journals = mutableListOf<List<Input>>()
        val runs =
            Campaign<World, Input>(season.episodes.size, { _, episode, run ->
                if (episode ==
                    1
                ) {
                    journals += run.journal
                }
            }) {
                _,
                episode,
                previous,
                policy,
                rng,
                ->
                val pack = season.episodes[episode - 1]
                val start = World.start(season.title, pack, previous?.result?.carry ?: Carry())
                VmRun(pack, season.title.manifest.vocab).play(start, policy, rng)
            }.run(400, 1, PolicyMix.alone())
        assertEquals(emptyList(), runs.report.failures)
        val over = journals.count { run -> run.any { it is Input.Timeout } }
        val opened = journals.count { run -> run.none { it is Input.Timeout } }
        System.out.appendLine("The minutes ran out in $over of ${journals.size} evenings")
        assertTrue(over > 80 && opened > 40, "$over of ${journals.size}")
    }

    /** A clock belongs to the director, and without a borrowed phone nobody takes one back. */
    @Test
    fun aTitleWithoutABorrowedPhoneIsPlayedAsBefore() {
        val plain = with(pack) { EpisodePack(header, ops, interactions, direction = direction - ExamTable.TABLE.name) }
        assertEquals(emptyList(), ExamMoves.moves(plain, waiting, null))
        assertEquals(1, ExamMoves.moves(pack, waiting, null).size)
    }

    /** The robot that plays well leaves the lock only where the writer means it to be left. */
    @Test
    fun leavingIsRightWhereTheWriterSaysSo() {
        for ((option, right) in mapOf(0 to true, 2 to false)) {
            val story = episode("onTimeout" to option)
            val move = ExamMoves.moves(story, Vm.run(story, World.start(title, story)), null).single()
            assertEquals(option to right, move.key?.option to move.right)
        }
    }

    /** The director runs the clock of a question that has one, and the robot leaves it to him. */
    @Test
    fun aQuestionWithoutAnAnswerForTheTimeCannotBeLeft() {
        for (other in listOf(episode("missLimit" to 3), episode("onTimeout" to 2, "deadline" to 60))) {
            assertEquals(emptyList(), ExamMoves.moves(other, Vm.run(other, World.start(title, other)), null))
        }
    }
}
