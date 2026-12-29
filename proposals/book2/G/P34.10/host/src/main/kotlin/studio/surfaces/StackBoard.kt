package studio.surfaces

import studio.apps.evidence.pin.PaperPin
import studio.apps.evidence.pin.StackPin
import studio.apps.evidence.pin.StackPin.Art
import studio.apps.evidence.pin.StackPin.Choice
import studio.apps.evidence.pin.StackPin.Panel
import studio.apps.evidence.pin.StackPin.Writer
import studio.surfaces.cross.GatherBoard
import studio.surfaces.cross.GatherBoard.Removal
import studio.surfaces.cross.GatherBoard.Request

/** Keep this attempt and writer across view replacements. Only dispatch a child returned by begin. */
internal class StackBoard(sizes: Set<Int>, private val writer: Writer = Writer()) {
    val board = GatherBoard<Choice>(sizes, object : GatherBoard.Writer {
        override val ready get() = writer.revision != null
        override fun reserve(removal: Removal) = writer.reserve(removal)
        override fun record(child: Any, committed: Boolean) = writer.record(child, committed)
        override fun acknowledge(child: Any) = writer.acknowledge(child)
    })

    inner class View {
        val reader = ReadingA11y(board)
        private val panels = mutableMapOf<String, Panel>()

        inner class Picker<I : Any>(
            private val request: Request,
            source: PaperPin<Art<I>>,
            id: String,
            caption: String,
            acceptsPins: Boolean,
            acceptsFiles: Boolean,
        ) {
            private val panel = panels.getOrPut(id) { Panel(writer) }
            private val picker = StackPin(source, id, caption, panel).Picker(acceptsPins, acceptsFiles)
            val whole get() = picker.whole
            val files get() = picker.files
            var expanded by picker::expanded
            fun dismiss() = picker.dismiss()

            fun begin(shown: Choice) = reader.beginUse(request, shown) { eligible ->
                picker.begin(shown, eligible)
            }
        }
    }
}
