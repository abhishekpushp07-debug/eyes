package studio.engine

import studio.engine.session.TitleSession
import studio.script.model.pack.TitlePack

public object ListJournal {
    public fun length(session: TitleSession): Int = session.journal.inputs.size
    public fun mini(): TitlePack = sample().first
}
