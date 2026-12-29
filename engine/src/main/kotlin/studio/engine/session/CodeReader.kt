package studio.engine.session

import studio.engine.field.wordsOrder
import studio.engine.session.ReplayCodes.Companion.ANSWER
import studio.engine.session.ReplayCodes.Companion.BOOKMARK
import studio.engine.session.ReplayCodes.Companion.BOOKMARK_PART
import studio.engine.session.ReplayCodes.Companion.CHOSEN
import studio.engine.session.ReplayCodes.Companion.COMPOSED
import studio.engine.session.ReplayCodes.Companion.DISMISS
import studio.engine.session.ReplayCodes.Companion.DROP
import studio.engine.session.ReplayCodes.Companion.DROP_EARLIER
import studio.engine.session.ReplayCodes.Companion.DROP_PART
import studio.engine.session.ReplayCodes.Companion.FILE
import studio.engine.session.ReplayCodes.Companion.FILL
import studio.engine.session.ReplayCodes.Companion.HINT
import studio.engine.session.ReplayCodes.Companion.LAID
import studio.engine.session.ReplayCodes.Companion.MISS
import studio.engine.session.ReplayCodes.Companion.ORDERED
import studio.engine.session.ReplayCodes.Companion.PIN
import studio.engine.session.ReplayCodes.Companion.PROOF
import studio.engine.session.ReplayCodes.Companion.SAVE
import studio.engine.session.ReplayCodes.Companion.SAVE_EARLIER
import studio.engine.session.ReplayCodes.Companion.SAVE_PART
import studio.engine.session.ReplayCodes.Companion.SEND
import studio.engine.session.ReplayCodes.Companion.SHOWN
import studio.engine.session.ReplayCodes.Companion.SIGNED
import studio.engine.session.ReplayCodes.Companion.SILENCE
import studio.engine.session.ReplayCodes.Companion.TIMEOUT
import studio.engine.vm.Input
import studio.engine.vm.UNMATCHED
import studio.engine.vm.addressed
import studio.engine.world.PlayerPin
import studio.kernel.AssetId
import studio.kernel.PinId
import studio.kernel.ThreadId
import studio.script.model.ir.ClauseTarget
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack

/** Reads what [ReplayCodes] wrote. It throws where the codes and the script no longer fit together. */
internal class CodeReader(
    private val title: TitlePack,
    private val pack: EpisodePack,
    private val pins: List<PinId>,
    private val codes: List<Int>,
) {
    private val episode = pack.header.episode
    private val source = codes.iterator()
    private val choices =
        pack.interactions.flatMapIndexed { question, def ->
            def.options.indices.map { option -> Input.Choose(question, option) }
        }

    fun inputs(): List<Input> =
        buildList {
            while (source.hasNext()) add(read())
        }

    @Suppress("CyclomaticComplexMethod")
    private fun read(): Input =
        when (val tag = next()) {
            SEND -> Input.Send
            PROOF -> Input.Present(next(), pin())
            BOOKMARK -> Input.Present(next(), PlayerPin(thread(), next(), episode))
            PIN -> Input.PinIt(pins[next()])
            SAVE -> Input.SavePin(thread(), next())
            DROP -> Input.DropPin(thread(), next())
            BOOKMARK_PART -> Input.Present(next(), PlayerPin(thread(), next(), episode, part()))
            SAVE_PART -> Input.SavePin(thread(), next(), part())
            DROP_PART -> Input.DropPin(thread(), next(), part())
            SAVE_EARLIER -> earlier().run { Input.SavePin(thread, seq, part, episode) }
            DROP_EARLIER -> earlier().run { Input.DropPin(thread, seq, part, episode) }
            HINT -> Input.Hint(next())
            TIMEOUT -> Input.Timeout(next())
            DISMISS -> Input.Dismiss(next())
            FILL -> fill()
            COMPOSED -> answer { ClauseTarget(List(size()) { word() }) }
            ORDERED -> answer { List(size()) { word() }.wordsOrder() }
            ANSWER -> answer { option -> Target.Pick(next(), option) }
            LAID -> answer { SetOf(List(size()) { paper() }.filterNotNull().toSet()) }
            MISS -> Input.Submit(next(), UNMATCHED, option = Input.UNANSWERED)
            SIGNED -> Input.Fill.signed(next(), List(size()) { word() })
            SILENCE -> Input.Timeout(next(), next())
            SHOWN -> shown()
            CHOSEN -> Input.Choose(next(), next()).also { require(it in choices) }
            else -> choices[tag]
        }

    private fun answer(given: (Int) -> Target): Input.Submit {
        val interaction = next()
        val option = next()
        return Input.Submit(interaction, given(option), option = option)
    }

    private fun shown(): Input {
        val option = next()
        val left = next().takeIf { it >= ZERO }
        return requireNotNull(read() as? Input.Present).copy(option = option, left = left)
    }

    /** One that he showed as a line of his own may stand in no list of what he holds. */
    private fun pin(): PinId {
        val code = next()
        return if (code < ZERO) pack.pins.first { it.id.value.code == code }.id else pins[code]
    }

    /** A file that an update took away has left the table. */
    private fun paper(): Target? =
        when (next()) {
            ANSWER -> next().let { option -> Target.Pick(next(), option) }
            PIN -> Target.Pin(PinId(word()))
            FILE -> AssetId(word()).takeIf(::exists)?.let { Target.File(it) }
            else -> Target.Sequence(listOf(Target.Thread(ThreadId(word())), Target.Pick(next())))
        }

    private fun exists(file: AssetId): Boolean =
        title.files
            ?.files
            .orEmpty()
            .any { it.id == file }

    /** The saves of the first book hold its place in the list. */
    private fun thread(): ThreadId {
        val code = next()
        return (if (code < ZERO) title.cast.threads.first { it.id.value.code == code } else title.cast.threads[code]).id
    }

    /** No letters mean the whole row. */
    private fun earlier(): PlayerPin {
        val row = PlayerPin(thread(), next(), next())
        val part = word()
        return if (part.isEmpty()) row else row.copy(part = requireNotNull(addressed(part)))
    }

    private fun fill(): Input.Fill {
        val page = next()
        return Input.Fill(page, List(size()) { next() })
    }

    private fun word(): String = String(CharArray(size()) { next().toChar() })

    private fun part(): Target = requireNotNull(addressed(word()))

    private fun size(): Int = next().also { require(it in ZERO..codes.size) }

    private fun next(): Int = source.next()

    private companion object {
        const val ZERO = 0
    }
}
