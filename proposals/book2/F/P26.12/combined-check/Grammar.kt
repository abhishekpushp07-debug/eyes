package studio.script.compiler.sem

import studio.script.model.TitleManifest

class EventDef(val kind: String, val fields: Map<String, String> = emptyMap())
class EventGrammar(val title: TitleManifest) {
    fun classify(text: String) = EventDef(if (text == "typing") "typing.start" else "plain")
}
class DelayHint(val storyMinutes: Int)
class DelayHints {
    fun read(text: String) = if (text == "pause") DelayHint(2) else null
}
