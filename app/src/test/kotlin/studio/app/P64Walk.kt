package studio.app

import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import studio.engine.director.DirectorMode
import studio.engine.director.TimePolicy
import studio.engine.session.CallState
import studio.engine.session.SessionStatus
import studio.engine.session.call
import studio.engine.session.callWith
import studio.engine.vm.Input
import studio.kernel.TitleId
import studio.script.model.Words
import studio.script.model.words.P64Words

/**
 * One evening on the real phone, next to the engine alone. After every answer the two worlds are the same one.
 * [policy] is what he says when the first clock of the title asks him. [inCall] is told once of every state of every
 * call, and once more when somebody has spoken in it. [beforeAnswer] comes while a question of a call is open, and once
 * more when the thing is in his hand.
 */
internal class P64Walk(
    private val player: SlicePlayer,
    private val road: P64Road,
    private val policy: TimePolicy = TimePolicy.Standard,
    private val inCall: SlicePlayer.(CallState) -> Unit = {},
    private val beforeAnswer: SlicePlayer.(Input) -> Unit = {},
) {
    private val twin = SliceTwin(P64Twin.title, P64Twin.pack)
    private var seen: Pair<Class<*>, Boolean>? = null
    private var asked = false
    private val given = mutableListOf<Input.Present>()

    fun walk() {
        runCatching(::evening).onFailure { throw AssertionError(sight(), it) }
    }

    private fun evening() {
        val plan = P64Twin.walk(road)
        player.boot(TitleId("p64"))
        player.progress = ::phone
        for (input in plan.inputs) {
            player.reachDecision()
            player.settle(BOUNDARY)
            answer(input)
        }
        player.reachDecision()
        check(player.state.status == SessionStatus.EPISODE_ENDED) { "Stands at ${player.state.director.mode}" }
        check(player.session.debugHash() == plan.hash)
    }

    /** What stood on the phone when it went no further. */
    private fun sight(): String {
        val state = player.state
        val seen = player.nodes().filter { it.action() != null }.flatMap { it.labels() }
        val stand = state.director.run { "$mode at $focus, wants ${notices.map { it.context }}" }
        return "${state.call} $stand, asked=${state.interaction?.index} of ${state.callWith}: $seen"
    }

    private fun answer(input: Input) {
        val before = player.state.committedInputs
        check(before == twin.inputs.size)
        if (player.state.director.deadline != null && !asked) sayHowTimeRuns()
        if (player.state.call !is CallState.Idle) comesBack { player.beforeAnswer(input) }
        when {
            player.state.call is CallState.Idle -> player.act(P64Twin.pack, input)
            input == Input.Send -> player.press("say", find { it.startsWith(words(P64Words.TAP_TO_SAY)) })
            input is Input.Choose -> label(input)?.let { label -> player.press("choice", find { it == label }) }
            input is Input.Present -> hold(input)
        }
        player.advanceUntil("commit $before of $input") {
            player.state.committedInputs > before || player.state.lastRejection != null
        }
        check(player.state.lastRejection == null) { "Refused: $input" }
        twin.apply(input)
        check(player.session.debugHash() == twin.hash) { "World differs after $input" }
        player.settle(BOUNDARY)
    }

    private fun hold(input: Input.Present) {
        val pin = P64Twin.pack.pins.single { it.id == input.pin }
        find { it == pin.title }
        for (before in given.filter { it.interaction == input.interaction }) seenAlready(before)
        given += input
        val give = listOf(words(P64Words.TELL_IT), words(P64Words.SHOW_IT))
        player.press("thing", find { it == pin.title })
        comesBack { player.beforeAnswer(input) }
        // A phone that was closed meanwhile has laid the thing back on the table.
        if (player.nodes().none { it.gives(give::contains) }) player.press("thing", find { it == pin.title })
        player.press("show", find(give::contains))
    }

    /** Whoever was away hears her last line again before he can reply yet. A tap that comes too soon counts for nothing. */
    private fun comesBack(from: () -> Unit) {
        from()
        player.reachDecision()
        player.settle(BOUNDARY)
    }

    /** What she would not take lies there pale, says so, and cannot be shown again. */
    private fun seenAlready(before: Input.Present) {
        val title =
            P64Twin.pack.pins
                .single { it.id == before.pin }
                .title
        val thing = player.nodes().single { title in it.labels() }
        check(thing.action() == null) { "$title can be shown twice" }
        check(thing.config.getOrNull(SemanticsProperties.StateDescription) == words(P64Words.SHOWN_BEFORE))
    }

    /** Null: he does nothing, and the ring ends by itself. */
    private fun label(input: Input.Choose): String? {
        val question = P64Twin.pack.interactions[input.interaction]
        val label = question.options[input.option].label
        if (question.prompt != RING) return label
        return when (label) {
            P64Road.PICK_UP -> words(P64Words.ANSWER)
            P64Road.NOT_NOW -> words(P64Words.DECLINE)
            P64Road.LET_IT_RING -> words(P64Words.CLOCK_PASS).takeIf { policy == TimePolicy.Untimed }
            else -> label.also { writes() }
        }
    }

    /** The sheet with his lines comes up from below. */
    private fun writes() {
        player.press("message", find { it == words(P64Words.MESSAGE) })
        player.settle(BOUNDARY)
    }

    /** The ring stands still while he is asked. */
    private fun sayHowTimeRuns() {
        val answer = words(if (policy == TimePolicy.Untimed) P64Words.CLOCK_UNTIMED else P64Words.CLOCK_STANDARD)
        player.press("clock", find { it.startsWith(answer.substringBefore(HOLE)) })
        player.advanceUntil("clock") { player.state.director.timePolicy == policy }
        player.settle(BOUNDARY)
        asked = true
    }

    /** What a hand does without being asked: it takes a call, and it makes the one that the story waits for. */
    private fun phone() {
        val state = player.state
        val call = state.call
        val sight = call.javaClass to (((call as? CallState.Connected)?.elapsedMs ?: STILL) > STILL)
        if (call != CallState.Idle && sight != seen) player.inCall(call)
        seen = sight
        if (call is CallState.Connected && policy == TimePolicy.Untimed) tap(words(P64Words.GO_ON))
        if (call is CallState.Ringing && state.interaction == null) tap(words(P64Words.ANSWER))
        if (state.callWith != null && waits()) player.advanceUntil("his hand for the call") { reach() }
    }

    /** After six rings the call is small, and one that he has to make always is. */
    private fun reach(): Boolean {
        for (word in listOf(P64Words.CALL_NOW, P64Words.BACK_TO_CALL, P64Words.ANSWER)) {
            tap(words(word).substringBefore(HOLE))
        }
        return !waits()
    }

    private fun waits() = player.state.director.mode == DirectorMode.WAITING_FOCUS

    private fun tap(label: String) {
        player.nodes().firstOrNull { it.gives { word -> word.startsWith(label) } }?.let { player.press(label, it) }
    }

    private fun find(match: (String) -> Boolean): SemanticsNode {
        var found: SemanticsNode? = null
        player.advanceUntil("a button in the call") {
            found = player.nodes().firstOrNull { it.gives(match) }
            found != null
        }
        return checkNotNull(found)
    }

    private fun SemanticsNode.gives(match: (String) -> Boolean) = action() != null && labels().any(match)

    /** As the phone says it: this title speaks English. */
    private fun words(key: String): String = Words.of(P64Twin.title.manifest.locale).text(key)

    private companion object {
        const val BOUNDARY = 28
        const val HOLE = "{"
        const val STILL = 0L
        const val RING = "Wim is calling."
    }
}
