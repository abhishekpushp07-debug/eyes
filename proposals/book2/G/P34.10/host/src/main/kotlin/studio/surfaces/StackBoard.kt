package studio.surfaces

import studio.apps.evidence.pin.PaperPin
import studio.apps.evidence.pin.StackPin
import studio.apps.evidence.pin.StackPin.Art
import studio.apps.evidence.pin.StackPin.Choice
import studio.apps.evidence.pin.StackPin.File
import studio.apps.evidence.pin.StackPin.Panel
import studio.apps.evidence.pin.StackPin.Whole
import studio.apps.evidence.pin.StackPin.Writer.Attachment
import studio.surfaces.cross.GatherBoard.Answer
import studio.surfaces.cross.GatherBoard.Identity
import studio.surfaces.cross.GatherBoard.Request
import studio.surfaces.cross.PickerJournal

/** The same journal owns the gather board, every hosted picker and the restored child. */
internal class StackBoard(private val journal: PickerJournal) {
    companion object {
        fun key(choice: Choice) = when (choice) {
            is Whole -> "pin:${choice.pin}"
            is File -> "file:${choice.file}"
        }
    }

    val board = journal.board
    private var current: View? = null
    private var mounted: () -> Boolean = { true }

    /** A delayed result can cross a reopen. It cannot acknowledge the child or issue another edit. */
    fun receipt(id: Identity, committed: Boolean): Boolean {
        val child = journal.outstanding ?: return false
        return board.checkpoint(child)?.id == id && journal.receipt(child, committed)
    }

    inner class View {
        val owner get() = journal
        private val reader = ReadingA11y(board)
        private val panels = mutableMapOf<String, Panel>()
        init {
            current = this
        }

        fun gather(
            label: (String) -> String,
            count: (Int) -> String,
            submit: (Answer<String>) -> Boolean,
        ) = reader.gather(label, count, submit)

        /** The frame can change inside a synchronous provider, without a new reader yet. */
        fun gatherMounted(
            live: () -> Boolean,
            label: (String) -> String,
            count: (Int) -> String,
            submit: (Answer<String>) -> Boolean,
        ): ReadingA11y.Reading? {
            if (!live()) return null
            val reading = gather(label, count, submit) ?: return null
            if (!live()) {
                dispose()
                return null
            }
            mounted = live
            val rows = reading.rows.map { row ->
                ReadingA11y.Row(row.label) { if (live()) row.remove() else null }
            }
            val send = reading.send?.let { action -> { live() && action() } }
            val find = reading.find?.let { action ->
                {
                    val request = if (live()) action() else null
                    if (request != null && !live()) {
                        board.cancel(request)
                        null
                    } else request
                }
            }
            return ReadingA11y.Reading(rows, reading.countLabel, send, find)
        }

        fun dispose() {
            if (current === this) current = null
            reader.dispose()
        }

        inner class Picker<I : Any>(
            private val request: Request,
            source: PaperPin<Art<I>>,
            id: String,
            caption: String,
            acceptsPins: Boolean,
            acceptsFiles: Boolean,
        ) {
            private fun live() = current === this@View && board.pending === request &&
                journal.outstanding == null && mounted()

            // A stale or pending request must not even resolve the pin's papers or replace a live slot.
            private val options = if (!live()) null else {
                val panel = panels.getOrPut(id) { Panel() }
                StackPin(source, id, caption, panel).Options(acceptsPins, acceptsFiles, ::live)
            }
            val whole get() = options?.whole
            val files get() = options?.files.orEmpty()
            var expanded: Boolean
                get() = options?.expanded == true
                set(value) { options?.expanded = value }
            fun dismiss() = options?.dismiss()

            fun begin(shown: Choice): Attachment? = reader.beginUse(request, key(shown)) { eligible ->
                if (options?.confirm(shown, eligible) == true) Attachment(shown) else null
            }
        }
    }
}
