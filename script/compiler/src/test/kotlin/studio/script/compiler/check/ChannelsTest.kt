package studio.script.compiler.check

import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.compiler.SmallTitle
import studio.script.model.ir.ContactTarget
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Target
import studio.script.model.story.ChannelWords
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

internal class ChannelsTest {
    @Test
    fun theWordsOfBothWaysAreTheLineThatFollows() {
        val title = title(written = "The key is in the blue boot.", texted = "The key is in the blue boot.")
        val season = title.with()
        assertEquals(emptyList(), season.problems.filter { it.code == WatchCodes.CHANNEL })
        val table = ChannelWords.TABLE.of(season.episodes.single().pack)
        assertEquals(mapOf(QUESTION to "The key is in the blue boot."), table?.words)
        val ways = listOf(Target.Thread(ThreadId("tove")), Target.Thread(ThreadId("sms-tove")))
        val question =
            season.episodes
                .single()
                .pack.interactions[QUESTION]
        assertEquals(ways, question.options.indices.mapNotNull(question::way))
        assertEquals(emptyList(), title.withHerFace(), "and at the door")
    }

    @Test
    fun aQuestionThatIsNoneIsNamed() {
        assertContains(fault(texted = "The key is in the red boot."), "Not the words of line 11")
        assertContains(fault(texted = null), "After 'As a text' the player writes nothing in 'sms-tove'")
        val one = SmallTitle("@ Tove\n? Tell her.\n- [ok] Here => {HERE}").bind(EPISODE, bind("thread(tove)", null))
        assertContains(one.fault(), "One way is no choice")
        assertContains(fault(second = "thread(old)"), "Nobody can write in 'old'")
        assertContains(fault(second = null), "Every option names its way")
    }

    @Test
    fun withoutWaysItStaysAListOfAnswers() {
        val season = title(bound = false).with()
        assertEquals(emptyList(), season.problems.filter { it.code == WatchCodes.CHANNEL })
        assertEquals(null, ChannelWords.TABLE.of(season.episodes.single().pack))
    }

    private fun fault(
        texted: String? = "The key is in the blue boot.",
        second: String? = "thread(sms-tove)",
    ): String = title(texted = texted, second = second).fault()

    private fun SmallTitle.fault(): String = with().problems.single { it.code == WatchCodes.CHANNEL }.message

    /** The same season with a third way that no bind file can name yet. */
    private fun SmallTitle.withHerFace(): List<String> {
        val whole = episodes.single()
        val question = whole.pack.interactions.single()
        val door = OptionDef("At the door", targets = listOf(ContactTarget(ContactId("tove"))))
        val asked =
            InteractionDef(
                question.present,
                question.tool,
                question.resolve,
                question.prompt,
                null,
                question.options + door,
            )
        val pack = EpisodePack(whole.pack.header, whole.pack.ops, listOf(asked))
        return Channels.check(SeasonInput(source, season, listOf(whole.copy(pack = pack)))).map { it.message }
    }

    private fun title(
        written: String = "The key is in the blue boot.",
        texted: String? = written,
        second: String? = "thread(sms-tove)",
        bound: Boolean = true,
    ): SmallTitle {
        val script =
            """
            @ ARCHIVE · Old
            28 Feb 2030 Tove: The first boot I ever painted.
            @ Tove
            09:00 Tove: Where is it?
            ? Tell her.
            - [ok] Here => {HERE}
            - [ok] As a text => {TEXT}
            09:01 ME: Wait.
            % IF HERE | Here
            09:02 ME: $written
            % END
            % IF TEXT | There
            @ SMS · Tove
            09:02 ${if (texted == null) "Tove: Hello?" else "ME: $texted"}
            % END
            """
        val title = SmallTitle(script)
        return if (bound) title.bind(EPISODE, bind("thread(tove)", second)) else title
    }

    private fun bind(
        first: String,
        second: String?,
    ): String {
        val head = "[[choice]]\nat = 'Tell her.'\npresent = \"tool\"\ntool = \"channel\"\n"
        val here = "[[choice.option]]\nat = \"Here\"\ntargets = [\"$first\"]\n"
        return head + here + second?.let { "[[choice.option]]\nat = \"As a text\"\ntargets = [\"$it\"]\n" }.orEmpty()
    }

    private companion object {
        const val EPISODE = 1
        const val QUESTION = 0
    }
}
