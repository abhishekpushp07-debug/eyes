package studio.surfaces.hearing

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import studio.engine.query.InteractionView
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.surfaces.coach.Finger
import studio.surfaces.coach.Gesture
import studio.surfaces.coach.GestureCoach
import studio.surfaces.coach.showOnce

/** Shows once how a paper is pulled up from the table. The save knows it by the question under which he saw it. */
internal class TableCoach(
    private val session: TitleSession,
) {
    /** One table under all four kinds of question, so he has seen it when he has seen it in one of them. */
    private val coach =
        GestureCoach(
            setOf(TABLE).filterTo(mutableSetOf()) {
                session.state.value.viewState.coached
                    .any(ROOM::contains)
            },
        )

    /** At the first question that waits for a paper. Whoever has had one in his hand knows it. */
    @Composable
    fun show(
        page: BoxScope,
        place: HearingPlace,
        question: InteractionView,
    ) {
        val pulled = place.state.table.reading != null || place.state.hush.paper != null
        LaunchedEffect(pulled) { if (pulled) coach.learnt(TABLE) }
        if (pulled || place.papers.isEmpty()) return
        val playback = session.state.value.playback
        page.showOnce(coach, TABLE, question.index, PULL_UP) {
            question.tool?.let { session.intent(Intent.CoachSeen(playback, question.index, it)) }
        }
    }
}

/** The four questions of a room, as the save knows them. */
private val ROOM = setOf("exhibit", "chain", OBJECTION, "plea")
private const val TABLE = "table"
private const val THUMB = 0.27f
private const val ON_THE_TABLE = 0.94f
private const val PULLED = 0.62f

/** From the first paper on his table upward, as far as a thumb goes. */
internal val PULL_UP = Gesture(Finger(x = THUMB, y = ON_THE_TABLE), Finger(x = THUMB, y = PULLED), "hearing.table.pull")
