package studio.app.debug

import android.content.Intent
import studio.kernel.TitleId

internal data class DebugIntents(
    val title: TitleId?,
    val menu: Boolean,
    val play: Boolean,
    val policy: RobotPolicy,
    val seed: Long,
    val stop: Int?,
) {
    companion object {
        fun from(intent: Intent?): DebugIntents {
            val selected = intent?.getStringExtra("studio.debug.policy")
            return DebugIntents(
                intent?.getStringExtra("studio.debug.title")?.let { TitleId.of(it).getOrNull() },
                intent?.getBooleanExtra("studio.debug.menu", false) == true,
                intent?.getBooleanExtra("studio.debug.play", false) == true,
                RobotPolicy.entries.firstOrNull { it.name.equals(selected, ignoreCase = true) } ?: RobotPolicy.FIRST,
                intent?.getLongExtra("studio.debug.seed", DEFAULT_SEED) ?: DEFAULT_SEED,
                intent?.getIntExtra("studio.debug.stop", NOWHERE)?.takeIf { it > NOWHERE },
            )
        }
    }
}

private const val DEFAULT_SEED = 1L
private const val NOWHERE = 0
