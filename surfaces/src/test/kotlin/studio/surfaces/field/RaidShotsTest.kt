package studio.surfaces.field

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class RaidShotsTest {
    @Test
    fun empty() = shot("field-raid-empty", RaidDraft(HouseSample.brief))

    @Test
    fun choosing() =
        shot(
            "field-raid-choosing",
            RaidDraft(HouseSample.brief, mapOf("two" to "yard")).also {
                it.pick(HouseSample.unit("four"))
            },
        )

    @Test
    fun half() = shot("field-raid-half", RaidDraft(HouseSample.brief, mapOf("two" to "yard", "four" to "gate")))

    @Test
    fun ready() = shot("field-raid-ready", RaidDraft(HouseSample.brief, ALL).also { it.ask(open = true) })

    private fun shot(
        name: String,
        draft: RaidDraft,
    ) = fieldShots(name) { raidScene(draft, HouseSample.plan, PROMPT) }

    private companion object {
        const val PROMPT = "Somebody will run. Which door does each unit take?"
        val ALL = mapOf("two" to "yard", "four" to "side", "six" to "gate")
    }
}
