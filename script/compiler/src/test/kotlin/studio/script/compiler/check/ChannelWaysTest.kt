package studio.script.compiler.check

import studio.kernel.ContactId
import studio.script.compiler.SmallTitle
import studio.script.model.ir.ContactTarget
import studio.script.model.ir.OptionDef
import studio.script.model.story.ChannelWords
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

/** Which ways the player can take, and which line belongs to a way. */
internal class ChannelWaysTest {
    private val ask = "@ Tove\n09:00 Tove: Where is it?\n? Tell her.\n- [ok] Here => {HERE}\n- [ok] There => {THERE}\n"

    @Test
    fun aGroupThatStoodThereInOneWorldOnlyIsNotSeen() {
        val early =
            "@ Tove\n? Who asks?\n- [ok] All => Good. {ALL}\n- [ok] She => Good. {SHE}\n" +
                "% IF ALL | Yard\n@ GROUP · Yard\n08:50 Rask: Who has a boat?\n% END\n"
        val yard = title(early + ask + said("GROUP · Yard"), "yard")
        assertContains(yard.faults().single(), "seen nothing in 'yard'")
    }

    @Test
    fun aGroupInWhichOnlyANoticeStandsIsSeen() {
        val made = "@ GROUP · Yard\n* Tove added Rask\n"
        assertEquals(emptyList(), title(made + ask + said("GROUP · Yard"), "yard").faults())
    }

    @Test
    fun twoFacesHaveNoWords() {
        val faces = listOf("tove", "rask").map { OptionDef("To $it", targets = listOf(ContactTarget(ContactId(it)))) }
        val found = Channels.check(title(ask + said("SMS · Tove"), "sms-tove").channel { faces })
        assertContains(found.single().message, "One way has to be written")
    }

    @Test
    fun aBranchThatSaysNotHereBelongsToTheOtherWay() {
        val season = title(ask + said("SMS · Tove", "-HERE"), "sms-tove").with()
        val table = ChannelWords.TABLE.of(season.episodes.single().pack)
        assertEquals(listOf("In the blue boot."), table?.words?.values?.toList())
    }

    private fun SmallTitle.faults() = with().problems.filter { it.code == WatchCodes.CHANNEL }.map { it.message }

    private fun said(
        second: String,
        branch: String = "THERE",
    ) = "% IF HERE | Here\n@ Tove\n09:02 ME: In the blue boot.\n% END\n" +
        "% IF $branch | There\n@ $second\n09:02 ME: In the blue boot.\n% END\n"

    private fun title(
        script: String,
        second: String,
    ): SmallTitle {
        val question = "[[choice]]\nat = 'Tell her.'\npresent = 'tool'\ntool = 'channel'\n"
        val here = "[[choice.option]]\nat = 'Here'\ntargets = ['thread(tove)']\n"
        val there = "[[choice.option]]\nat = 'There'\ntargets = ['thread($second)']\n"
        return SmallTitle(script).bind(EPISODE, question + here + there)
    }

    private companion object {
        const val EPISODE = 1
    }
}
