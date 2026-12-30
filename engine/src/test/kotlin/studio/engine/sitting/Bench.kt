package studio.engine.sitting

import studio.engine.SessionClock
import studio.engine.director.Pace
import studio.engine.perform
import studio.engine.session.Intent
import studio.engine.sessionClock
import studio.engine.sitting.SittingReader.Tender
import studio.engine.vm.Input
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack

/** The player before the bench: what he lays down, says and has said, in a real session. */
internal class Bench(
    private val time: SessionClock,
) {
    val session = time.director
    val reader = SittingReader(session)
    val sent = mutableListOf<Input.Submit>()

    fun lay(
        vararg items: Target,
        line: Int? = null,
    ): Tender = reader.tender(session.state.value, items.toList(), line, ::deliver)

    private fun deliver(input: Input.Submit) {
        sent.add(input)
        time.perform(Intent.Play(input))
    }

    fun play(input: Input) = perform(Intent.Play(input))

    fun perform(intent: Intent) = time.perform(intent)

    fun chosen(ask: Int) =
        session.world.pending
            .attempt(ask)
            .tried
            .toList()
}

internal fun Room.sit(
    title: TitlePack = this.title,
    act: Bench.() -> Unit,
) = (title to pack).sessionClock().use { time ->
    time.perform(Intent.Unlock())
    time.perform(Intent.SetPace(Pace.INSTANT))
    for (chat in listOf(desk, second, desk)) time.perform(Intent.Focus(OpContext.InThread(chat)))
    Bench(time).act()
}
