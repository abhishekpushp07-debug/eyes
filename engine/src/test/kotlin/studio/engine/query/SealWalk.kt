package studio.engine.query

import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import studio.engine.MemoryFileSpace
import studio.engine.SamplePacks
import studio.engine.SaveRig
import studio.engine.casefile.FourDays
import studio.engine.casefile.THIS
import studio.engine.casefile.caseFile
import studio.engine.casefile.laid
import studio.engine.director.DirectorMode
import studio.engine.save.AtomicStore
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.call
import studio.engine.sitting.SittingReader
import studio.engine.sitting.SittingView
import studio.engine.vm.Input
import studio.engine.vm.UNMATCHED
import studio.engine.vm.grounds
import studio.engine.vm.messageRow
import studio.engine.vm.table
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target

/**
 * A real session that plays the last three days in its own time, with the inputs of [road]. It keeps every frame that was
 * ever published, every sound, and what the listener of a case let the screen know.
 */
internal class SealWalk(
    days: List<EpisodePack>,
    road: Map<String, Int>,
) {
    private val hands = FourDays(road, days, shown = listOf(laid[road[FourDays.DRAWER] ?: THIS]))
    private val season = hands.play()
    private val rig =
        SaveRig(
            AtomicStore(
                MemoryFileSpace(),
            ).also { checkNotNull(it.save(hands.play(through = FourDays.FIRST).file).getOrNull()) },
            hands.title.manifest.id,
            SamplePacks { _, number -> hands.title to days[number.dec()] },
        )
    private val session = rig.open()
    private val room = SittingReader(session)
    val frames = mutableListOf<SessionState>()
    val signals = mutableListOf<String>()

    /** The case file and the envelope at every row, in the order of the story. */
    val files = mutableListOf<Look>()

    class Look(
        val frame: SessionState,
        val file: CaseFile,
        val envelope: CaseFile.Envelope?,
        val hearing: SittingView?,
    )

    init {
        rig.time.observe(session.state) { frames.add(it) }
        rig.time.observe(session.cues) { signals.add(it.toString()) }
        try {
            for (evening in season.evenings.drop(FourDays.FIRST)) {
                play(evening.pack.header.episode, evening.journal.inputs)
            }
        } finally {
            rig.close(session)
        }
    }

    private fun play(
        number: Int,
        inputs: List<Input>,
    ) {
        val before = frames.size
        act(Intent.StartEpisode(number))
        val left = ArrayDeque(inputs)
        repeat(PATIENCE) { if (session.state.value.status != SessionStatus.EPISODE_ENDED) go(left) }
        check(session.state.value.status == SessionStatus.EPISODE_ENDED && left.isEmpty()) { session.state.value }
        val shown = frames.drop(before).filter { it.episode.episode == number }.distinctBy { it.moment }
        rig.time.scope.launch {
            for (frame in shown) {
                files.add(Look(frame, session.caseFile(frame), Cases.envelope(session, frame), room.view(frame)))
            }
        }
        rig.time.advance(SECOND)
    }

    private fun go(left: ArrayDeque<Input>) {
        val frame = session.state.value
        val screen = frame.director
        when {
            screen.locked && screen.ending == null -> act(Intent.Unlock(screen.notices.lastOrNull()))
            screen.mode == DirectorMode.WAITING_FOCUS -> act(Intent.Focus(screen.notices.last().context))
            screen.ready != null || frame.decisionContext != null -> play(frame, left.removeFirst())
            else -> rig.time.advance(SECOND)
        }
        check(session.state.value.lastRejection == null) { "${session.state.value.lastRejection}" }
    }

    /** A case goes the way of the screen, which hears at once whether its papers may close. */
    private fun play(
        frame: SessionState,
        input: Input,
    ) {
        if (Cases.board(frame) == null) return act(Intent.Play(input.asGiven()))
        val laid = checkNotNull((input as Input.Submit).target.table()).items
        // The journal says by number which grounds took his table.
        val taken = frame.view.raw.grounds(checkNotNull(frame.view.pack), input.interaction, input.target)
        val sentence = (taken as? Target.Against)?.claim
        val table = Cases.Table(sentence, laid.mapNotNull { onTable(frame, it) }.toPersistentList())
        val close = { send: () -> Unit ->
            signals.add(HELD)
            send()
        }
        check(Cases.lay(session, frame, table, close) { signals.add("$it") })
        rig.time.advance(NOW)
    }

    /** A journal knows a message by its row and he by its words. */
    private fun onTable(
        frame: SessionState,
        paper: Target,
    ): Target? {
        val (thread, seq) = paper.messageRow() ?: return paper.takeUnless { it is Target.Pick || it == UNMATCHED }
        return session.visibleArgumentMessage(frame, thread, seq)
    }

    /** A journal says what came of a paper as well. He himself only shows it. */
    private fun Input.asGiven(): Input =
        when (this) {
            is Input.Present -> copy(option = null, left = null)
            is Input.Submit -> copy(option = null)
            else -> this
        }

    private fun act(intent: Intent) {
        session.intent(intent)
        rig.time.advance(NOW)
    }

    companion object {
        const val HELD = "the papers close"
        private const val NOW = 0L
        private const val SECOND = 1000L
        private const val PATIENCE = 2000
    }
}

/** What the player sees at one time. */
internal val SessionState.moment: Any get() = listOf(episode, view.revealed, status, decisionContext)

/** Everything that this frame answers to a screen. */
internal fun SessionState.told(): Map<String, String> {
    val selectors = Selectors(MutableStateFlow(this))
    val threads = view.raw.threads.keys
    val places = threads.map { OpContext.InThread(it) } + view.raw.timelines.keys
    val question = interaction
    return leaves(
        mapOf(
            "frame" to this,
            "selectors" to selectors,
            "rows" to places.associateWith(view::items),
            "timelines" to places.associateWith(selectors::timeline),
            "headers" to threads.associateWith(selectors::header),
            "chats" to threads.associateWith(selectors::currentConversation),
            "unread" to threads.associateWith(::unreadCount),
            "papers" to
                view.raw.inventory.pins.keys
                    .associate { it.value to selectors.pinFacts(it.value) },
            "origins" to
                view.raw.inventory.pins.keys
                    .associateWith(selectors::pinOrigin),
            "misses" to recordedToolMisses(),
            "waited" to delayedOptions(LONG),
            "board" to Cases.board(this),
            "decision" to question?.let(::decisionInfo),
            "argument" to question?.let(::argumentView),
            "line" to toolMissLine,
            "call" to call,
            "devices" to Watch.devices(this),
        ),
    )
}

private const val LONG = 600_000L
