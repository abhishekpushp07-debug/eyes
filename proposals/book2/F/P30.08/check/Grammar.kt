package studio.script.compiler.sem

import studio.script.model.TitleManifest

class EventDef(val kind: String)
class EventGrammar(@Suppress("UNUSED_PARAMETER") title: TitleManifest) {
    fun classify(text: String) = EventDef(if (text == "typing") "typing.start" else "plain")
}
