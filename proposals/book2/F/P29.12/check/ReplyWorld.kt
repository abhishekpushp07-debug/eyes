package studio.engine.query

import studio.engine.vm.Input

internal class ReplyWorld {
    var selected: String? = null
    val reads = mutableListOf<Input.Choose>()
}

internal fun ReplyWorld.replyLine(episode: Unit, interaction: Int, option: Int): String? {
    reads.add(Input.Choose(interaction, option))
    return selected
}
