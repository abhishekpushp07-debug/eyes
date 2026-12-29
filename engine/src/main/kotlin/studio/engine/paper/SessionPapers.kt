package studio.engine.paper

import kotlinx.collections.immutable.PersistentList
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.sitting.SittingReader

/** The papers of one session. Those of tonight grow with the story, those of finished evenings are rebuilt from the save. */
public class SessionPapers(
    private val session: TitleSession,
) : WrittenPapers {
    private val reader = SittingReader(session)

    override fun now(frame: SessionState): PersistentList<WrittenPaper> = reader.papers(frame)

    override suspend fun earlier(frame: SessionState): PersistentList<WrittenPaper> = session.pastPapers(frame)
}
