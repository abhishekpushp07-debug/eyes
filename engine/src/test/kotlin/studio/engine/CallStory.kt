package studio.engine

import kotlinx.serialization.json.JsonObject
import studio.engine.director.DirectorMode
import studio.engine.director.DirectorSnapshot
import studio.engine.director.DirectorState
import studio.engine.director.RevealLoop
import studio.engine.session.CallState
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.world.World
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.FlagId
import studio.kernel.ThreadId
import studio.script.model.Cast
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
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SysEvent
import studio.script.model.story.CallScript
import studio.testkit.VirtualDirector

/** One episode of a title with three people, written by hand as the compiler lowers it. */
internal class CallStory(
    ops: List<Op>,
    options: List<OptionDef> = emptyList(),
    direction: Map<String, JsonObject> = emptyMap(),
) {
    private val question = InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "What now?", null, options)
    private val base = sample()
    private val manifest = with(base.first.manifest) { TitleManifest(id, name, version, engineApi, seasons = seasons) }
    val title =
        base.first.copy(
            manifest = manifest,
            cast = Cast(listOf(asha, ravi, maa), listOf(chat, home, line, old)),
        )
    val pack =
        EpisodePack(
            base.second.header,
            ops + Op.Lock("", endsEpisode = true),
            listOf(question).filter { options.isNotEmpty() },
            direction = direction,
        )

    /** What the director showed when it had revealed so much, and what a save of that moment holds. */
    class Moment(
        val revealed: Int,
        val call: CallState,
        val script: CallScript?,
        val step: Step,
        val point: DirectorSnapshot,
    )

    /** Read everything as it comes, open every chat that asks, send every line, and choose [option]. */
    fun play(option: Int = FIRST): List<Moment> {
        val moments = mutableListOf<Moment>()
        var step = CheckedVm.run(pack, World.start(title, pack))
        director(null).use { time ->
            val loop = time.director
            loop.onStep(step)
            repeat(TICKS) {
                time.advance(TICK_MS)
                val state = loop.state.value
                if (moments.lastOrNull()?.revealed != state.revealed) {
                    moments += Moment(state.revealed, state.call, state.callScript, step, loop.snapshot())
                }
                val input = step.answer(option)
                if (state.mode == DirectorMode.WAITING_FOCUS) {
                    loop.focus(state.notices.last().context)
                } else if (input != null && (state.ready != null || state.mode == DirectorMode.IDLE)) {
                    step = checkNotNull(CheckedVm.apply(pack, step.world, input).getOrNull())
                    loop.onStep(step)
                }
            }
        }
        return moments
    }

    /** The first thing on the screen after the process died at this moment. */
    fun restored(moment: Moment): DirectorState =
        director(moment.point).use { time ->
            time.director.onStep(moment.step)
            time.advance(NOW)
            time.director.state.value
        }

    fun director(
        point: DirectorSnapshot?,
        locked: Boolean = false,
    ): VirtualDirector<RevealLoop, DirectorState> =
        VirtualDirector(
            { scope, clock -> RevealLoop(scope, title, pack, clock, locked = locked, restored = point) },
            { it.state },
        )

    private fun Step.answer(option: Int): Input? =
        when (block) {
            is Block.NeedsSend -> Input.Send
            is Block.NeedsChoice -> Input.Choose(FIRST, option)
            else -> null
        }

    companion object {
        private const val FIRST = 0
        private const val TICKS = 1_200
        private const val TICK_MS = 100L
        private const val NOW = 0L
        const val LENGTH = "0 min 52 sec"
        val asha = Contact(ContactId("asha"), "Asha", kind = ContactKind.ME)
        val ravi = Contact(ContactId("ravi"), "Ravi")
        val maa = Contact(ContactId("maa"), "Maa")
        val chat = thread("chat-ravi", ThreadKind.CHAT, asha, ravi)
        val home = thread("chat-maa", ThreadKind.CHAT, asha, maa)
        val line = thread("call-ravi", ThreadKind.CALL, ravi)
        private val old = thread("old-ravi", ThreadKind.ARCHIVE, asha, ravi)
        val inOldChat = Op.Enter(OpContext.InThread(old.id))
        val inChat = Op.Enter(OpContext.InThread(chat.id))
        val atHome = Op.Enter(OpContext.InThread(home.id))
        val onTheLine = Op.Enter(OpContext.InThread(line.id))

        fun event(
            kind: String,
            who: Contact = ravi,
            vararg more: Pair<String, String>,
        ): Op = Op.Sys(SysEvent("call.$kind", mapOf("who" to who.name) + more))

        fun ended(who: Contact = ravi): Op = event("ended", who, "dur" to LENGTH)

        fun Contact.says(text: String): Op = Op.Say(id, Body.Text(text))

        /** A choice that leaves a mark, spoken when it has quotation marks in the script. */
        fun option(
            label: String,
            flag: String,
            spoken: Boolean = false,
        ): OptionDef {
            val line = listOf(asha.says(label)).filter { spoken }
            return OptionDef(
                label,
                label.takeIf { spoken },
                ChoiceResult.RIGHT,
                flags = listOf(FlagId(flag)),
                outcome = line,
            )
        }

        private fun thread(
            id: String,
            kind: ThreadKind,
            vararg members: Contact,
        ) = ThreadDef(ThreadId(id), id, kind, members.last().name, AppId("chat"), members.map { it.id })
    }
}
