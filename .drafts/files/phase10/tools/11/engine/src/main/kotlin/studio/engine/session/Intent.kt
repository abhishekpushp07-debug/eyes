package studio.engine.session

import studio.engine.director.Notice
import studio.engine.director.Pace
import studio.engine.vm.Input
import studio.engine.world.Ctx

public sealed interface Intent {
    public data class Play(
        val input: Input,
    ) : Intent

    public data class Focus(
        val ctx: Ctx?,
    ) : Intent

    public data class Unlock(
        val notice: Notice? = null,
    ) : Intent

    public data object Hurry : Intent

    public data class SetPace(
        val pace: Pace,
    ) : Intent

    public data object Pause : Intent

    public data object Resume : Intent

    public data object ClearGate : Intent

    public data class StartEpisode(
        val n: Int,
    ) : Intent

    public data class View(
        val state: ViewState,
    ) : Intent

    public data object AcknowledgeNotice : Intent

    public data object Close : Intent
}
