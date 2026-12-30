package studio.surfaces.paper

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import studio.kernel.Lexicon
import studio.script.model.story.TypeHabits
import studio.script.model.words.P59Words
import studio.ui.kit.Studio
import studio.ui.phone.paper.CutPair
import studio.ui.phone.paper.TypedCut
import studio.ui.phone.paper.TypedPaper
import studio.ui.phone.paper.shown

/** Two pages and one habit. The row says what each page does and never whether they agree. */
@Immutable
internal class HabitRow(
    val id: String,
    val first: TypedPaper,
    val second: TypedPaper,
) {
    /** Of a page in [bare] it only says that there is nothing to measure the habit by, for nobody can see it there either. */
    fun says(
        lex: Lexicon,
        bare: List<TypedPaper> = emptyList(),
    ): String {
        val (one, other) =
            listOf(first, second).map { if (it in bare) lex.text(P59Words.HABIT_UNSEEN) else it.does(lex) }
        return lex.text(P59Words.PAIR, "name" to lex.text(name()), "first" to one, "second" to other)
    }

    private fun TypedPaper.does(lex: Lexicon): String {
        val habit =
            habits.traits()[id] ?: return lex.text(P59Words.HABIT_PLAIN, "value" to sought.traits()[id].orEmpty())
        return lex.text(NAMES.getValue(id).second, "value" to habit)
    }

    fun name(): String = NAMES.getValue(id).first

    companion object {
        private val NAMES =
            mapOf(
                TypeHabits.MARGIN to (P59Words.MARGIN to P59Words.HABIT_MARGIN),
                TypeHabits.LEADING to (P59Words.LEADING to P59Words.HABIT_LEADING),
                TypeHabits.AFTER_STOP to (P59Words.AFTER_STOP to P59Words.HABIT_STOP),
                TypeHabits.SINKS to (P59Words.SINKS to P59Words.HABIT_SINKS),
                TypeHabits.WORN to (P59Words.WORN to P59Words.HABIT_WORN),
                TypeHabits.NUMBERS to (P59Words.NUMBERS to P59Words.HABIT_NUMBERS),
            )

        /** What can be compared on two pages, always in the order in which a machine is described. */
        fun of(
            first: TypedPaper,
            second: TypedPaper,
        ): List<HabitRow> {
            val there = second.sought.traits().keys
            return first.sought
                .traits()
                .keys
                .filter { it in there }
                .map { HabitRow(it, first, second) }
        }
    }
}

/** Touched, a habit is pointed out on both pages, and its two cuts lie on one another as long as the finger stays. Kept, it becomes part of what the player says. */
@Composable
internal fun habitRow(
    row: HabitRow,
    shown: Boolean,
    kept: Boolean,
    show: () -> Unit,
    keep: (Boolean) -> Unit,
) {
    val lex = Studio.lexicon
    val label = Studio.type.meta.copy(color = Studio.colors.onSurfaceMedium)
    val says = row.says(lex, listOf(row.first, row.second).filter { it.shown(row.id) == null })
    val touch = remember { MutableInteractionSource() }
    val over by touch.collectIsPressedAsState()
    Row(
        Modifier.fillMaxWidth().background(if (shown) Studio.colors.surface3 else Studio.colors.surface1),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            Modifier
                .weight(FILL)
                .clickable(touch, LocalIndication.current, role = Role.Button, onClick = show)
                .semantics { contentDescription = says }
                .padding(PAD.dp),
            Arrangement.spacedBy(PAD.dp),
        ) {
            BasicText(lex.text(row.name()), Modifier.clearAndSetSemantics {}, label)
            CutPair(
                over,
                Modifier.clearAndSetSemantics {},
                first = { TypedCut(row.first, row.id, Modifier.fillMaxWidth(), row.second) },
                second = { TypedCut(row.second, row.id, Modifier.fillMaxWidth(), row.first) },
            )
        }
        keepBox(row.name(), kept, keep)
    }
}

/** Who listens hears which habit the box belongs to, and after every touch whether it is kept. */
@Composable
private fun keepBox(
    habit: String,
    kept: Boolean,
    keep: (Boolean) -> Unit,
) {
    val lex = Studio.lexicon
    val says = lex.text(P59Words.KEEP_HABIT, "name" to lex.text(habit))
    val state = lex.text(if (kept) P59Words.KEPT else P59Words.NOT_KEPT)
    Box(
        Modifier
            .background(if (kept) Studio.colors.accent else Studio.colors.surface2)
            .toggleable(kept, role = Role.Checkbox, onValueChange = keep)
            .semantics {
                contentDescription = says
                stateDescription = state
            }.sizeIn(minWidth = TOUCH.dp, minHeight = TOUCH.dp)
            .padding(PAD.dp),
        Alignment.Center,
    ) {
        val color = if (kept) Studio.colors.onAccent else Studio.colors.onSurfaceHigh
        BasicText(
            lex.text(P59Words.KEEP_ROW),
            Modifier.clearAndSetSemantics {},
            Studio.type.body.copy(color = color),
        )
    }
}

private const val FILL = 1f
private const val PAD = 8
private const val TOUCH = 48
