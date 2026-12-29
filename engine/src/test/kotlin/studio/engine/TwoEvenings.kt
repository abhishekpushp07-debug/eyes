package studio.engine

import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import studio.engine.director.Pace
import studio.engine.query.CallLog
import studio.engine.query.callLog
import studio.engine.save.AtomicStore
import studio.engine.session.Intent
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.session.call
import studio.engine.vm.Input
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.ContactKind
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SysEvent
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.script.model.story.CallScript
import kotlin.test.assertEquals

/** Two evenings of one phone: three missed, one taken, one turned down, one placed and kept, one that rang for nobody. */
internal abstract class TwoEvenings {
    private val fixture: Pair<TitlePack, EpisodePack> = sample()
    protected val chat =
        fixture.first.cast.threads
            .first { it.kind == ThreadKind.CHAT }
    protected val peer =
        fixture.first.cast.contacts
            .first { it.kind != ContactKind.ME && it.id in chat.members }
    protected val line =
        ThreadDef(ThreadId("call-peer"), "CALL · Peer", ThreadKind.CALL, peer.name, chat.host, listOf(peer.id))
    private val oldChat =
        ThreadDef(ThreadId("old-peer"), "ARCHIVE · Peer", ThreadKind.ARCHIVE, peer.name, chat.host, chat.members)
    protected val title = fixture.first.let { it.copy(cast = Cast(it.cast.contacts, it.cast.threads + line + oldChat)) }

    protected var pace = Pace.INSTANT

    private val monday =
        listOf(
            enter(chat),
            say("Written yesterday"),
            // He reads in an old chat about a call of last year. It is no call of this evening.
            enter(oldChat),
            ring("call.incoming"),
            ended("3 min 20 sec"),
            enter(chat),
            Op.Sys(SysEvent("call.missed", mapOf("n" to "3", "who2" to peer.name)), EVENING),
            ring("call.incoming"),
            enter(line),
            say("Zebra"),
            ended("0 min 52 sec"),
            Op.Lock("Night", true),
        )
    private val tuesday =
        listOf(
            enter(chat),
            say("Written today"),
            ring("call.incoming"),
            Op.Ask(ANSWER),
            ring("call.dialing"),
            enter(line),
            say("Giraffe"),
            enter(chat),
            say("Meanwhile"),
            enter(line),
            say("Okapi"),
            ended("1 min 5 sec"),
            ring("call.dialing"),
            enter(chat),
            say("Nobody there"),
            Op.Ask(LAST),
        )
    private val asked = question(null, OptionDef("Yes"), OptionDef("No"))
    private val exhibit = question("exhibit", OptionDef("Shown", targets = listOf(Target.Message(line.id, "Giraffe"))))

    protected fun evening(
        store: AtomicStore,
        seen: Int? = null,
        play: SaveRig.(TitleSession) -> Unit,
    ): CallLog =
        rig(store).use { rig ->
            val session = rig.open()
            rig.play(session)
            rig.log(session, seen).also { rig.close(session) }
        }

    protected fun rig(
        store: AtomicStore,
        kept: Boolean = true,
        shows: Boolean = false,
    ): SaveRig {
        val fields = JsonObject(mapOf("kept" to JsonPrimitive(kept)))
        val roles =
            buildJsonArray {
                add(JsonPrimitive("answer"))
                add(JsonPrimitive("decline"))
            }
        val direction =
            mapOf(
                "choice.${tuesday.indexOf(Op.Ask(ANSWER))}" to JsonObject(mapOf("call" to roles)),
                "call.${tuesday.indexOf(enter(line))}" to fields,
            )
        val packs =
            listOf(
                EpisodePack(fixture.second.header, monday),
                EpisodePack(
                    sample(episode = NEXT).second.header,
                    tuesday,
                    listOf(asked, if (shows) exhibit else asked),
                    direction = direction,
                ),
            ).map { it.withHashes() }
        return SaveRig(store, source = SamplePacks { _, episode -> title to packs[episode.dec()] })
    }

    protected fun SaveRig.twoEvenings(session: TitleSession) {
        play(session)
        assertEquals(SessionStatus.EPISODE_ENDED, session.state.value.status)
        session.intent(Intent.StartEpisode(NEXT))
        play(session)
        session.intent(Intent.Play(Input.Choose(ANSWER, DECLINE)))
        play(session)
    }

    /** A thumb that opens whatever the story waits for. */
    protected fun SaveRig.play(session: TitleSession) {
        session.intent(Intent.Unlock())
        session.intent(Intent.SetPace(pace))
        repeat(TURNS) {
            for (thread in listOf(chat, oldChat, line)) {
                session.intent(Intent.Focus(OpContext.InThread(thread.id)))
                time.advanceUntilIdle()
            }
        }
    }

    protected fun SaveRig.log(
        session: TitleSession,
        seen: Int? = null,
    ): CallLog {
        var earlier = emptyList<CallLog.Entry>()
        val frame = session.state.value
        time.scope.launch { earlier = session.pastCalls(frame) }
        time.advanceUntilIdle()
        return frame.callLog(earlier, seen)
    }

    private fun enter(thread: ThreadDef): Op = Op.Enter(OpContext.InThread(thread.id))

    private fun say(text: String): Op = Op.Say(peer.id, Body.Text(text))

    private fun ring(kind: String): Op = Op.Sys(SysEvent(kind, mapOf("who" to peer.name)))

    private fun ended(length: String): Op =
        Op.Sys(SysEvent(CallScript.ENDED, mapOf("who" to peer.name, "dur" to length)))

    private fun question(
        tool: String?,
        vararg options: OptionDef,
    ): InteractionDef {
        val present = if (tool == null) Presentation.DIALOG else Presentation.TOOL
        return InteractionDef(present, tool, Resolution.COMMIT, "Well?", null, options.toList())
    }

    protected companion object {
        const val NONE = 0
        const val FIRST = 1
        const val NEXT = 2
        const val ANSWER = 0
        const val DECLINE = 1
        const val LAST = 1
        const val GROUP = 3
        const val TAKEN = 52
        const val KEPT = 65
        const val TURNS = 5
        const val MINUTE = 30_000_000L
        val EVENING = StoryInstant(MINUTE)
    }
}
