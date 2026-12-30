package studio.app.walk

import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.pack.TitlePack

/** A page that people write on. Its app shows it by itself, so no row leads to it, and what is newest stands first. */
internal fun TitlePack.isPage(thread: ThreadDef): Boolean =
    thread.kind == ThreadKind.APP && manifest.apps.any { it.id == thread.host && it.kind in WRITTEN }

private val WRITTEN = setOf("social", "stream")
