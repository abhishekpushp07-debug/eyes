package studio.script.compiler

import org.junit.Rule
import org.junit.Test
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.PhoneRig.Companion.MORNING
import studio.script.compiler.PhoneRig.Companion.REPLY
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import kotlin.test.assertContains
import kotlin.test.assertEquals

/** Which conversations lie on which phone, who is in them, and where a line without a heading goes. */
@Suppress("MagicNumber")
internal class PhoneChatsTest {
    @get:Rule
    val rig = PhoneRig()

    private val end = "! 23:59 · Later"

    @Test
    fun aChatBelongsToThePhoneInTheHand() {
        val (_, pack) =
            rig.played(
                """
                # PHONE: Ash, from 09:00
                @ Kit
                09:01 Kit: Look.
                # PHONE: Nana, from 09:05
                @ Kit
                09:06 Kit: Here.
                # PHONE: Ash, from 09:10
                09:11 Kit: No heading above this line.
                $end
                """,
            )
        assertEquals(listOf("ash-kit", "nana-kit", "ash-kit"), pack.chats())
    }

    @Test
    fun aChatThatTheCastGivesToOnePhoneIsThereOnly() {
        val cast =
            cast(
                chat("ash-kit", "Kit", "CHAT", "'self', 'kit'", title = "Kitty"),
                chat("kit", "Kit", "CHAT", "'self', 'kit'"),
                chat("ash-crew", "GROUP · Crew", "GROUP", "'self', 'kit'"),
            )
        val hour = "$MORNING# PHONE: Joe, from 09:05\n@ Kit\n09:06 Kit: You too."
        val (title, _) = rig.played("$hour\n$end", cast = cast)
        val titles = title.cast.threads.associate { it.id.value to it.title }
        assertEquals("Kitty" to "Kit", titles["ash-kit"] to titles["joe-kit"])
        val group = "# PHONE: Kit, from 09:00\n@ GROUP · Crew\n09:01 Joe: Look.\n$end"
        val stranger = rig.errors(group, cast = cast).single()
        assertEquals(ProblemCode.STORY_PHONE_UNSURE to 3, stranger.code to stranger.ref?.line)
    }

    @Test
    fun aHeadingFindsItsAppAndAnAppIsNoChat() {
        val (title, _) =
            rig.played(
                """
                # PHONE: Ash, from 09:00
                @ Nana
                09:01 Nana: Rain.
                @ SMS · Nana
                09:02 Nana: Rain, by SMS.
                @ Files
                ? Look at the files
                - [ok] Yes => You look.
                - [ok] No => You wait.
                $end
                """,
            )
        assertEquals(
            mapOf("ash-nana" to "chat", "ash-sms-nana" to "messages"),
            title.cast.threads.associate { it.id.value to it.host.value },
        )
    }

    /** An app is on every phone. Its heading is declared once in cast.toml, as in a title on one phone. */
    @Test
    fun anAppIsDeclaredForEveryPhone() {
        val hour = "$MORNING@ Files\n$REPLY# PHONE: Kit, from 09:05\n@ Files\n${REPLY.replace("SEEN", "TWICE")}$end"

        fun undeclared(vararg chats: String) =
            rig.problems(hour, cast = cast(*chats)).filter { it.code == ProblemCode.SEMANTIC_THREAD_UNDECLARED }
        val said = undeclared().single()
        assertEquals(Severity.WARNING to 5, said.severity to said.ref?.line)
        assertEquals(emptyList(), undeclared(chat("files", "Files", "APP", "'self'")))
    }

    /** The id of a phone is one word, so two people can come to the same one. */
    @Test
    fun theIdOfAPhoneComesFromItsOwnerAndIsGivenOnce() {
        fun with(other: String) =
            """
            contacts = [
                { id = 'self', name = 'ME', kind = 'ME' },
                { id = 'ann-lee', name = 'Ann-Lee' },
                { id = '$other', name = 'Joe' },
            ]
            threads = []
            """
        val hour = "# PHONE: Ann-Lee, from 09:00\n@ Joe\n09:01 Joe: Look.\n# PHONE: Joe, from 09:05\n@ Ann-Lee\n$end"
        val (title, _) = rig.played(hour, cast = with("joe"))
        assertEquals(listOf("annlee-joe", "joe-ann-lee"), title.cast.threads.map { it.id.value })
        val twice = rig.errors(hour, cast = with("annlee")).first()
        assertEquals(ProblemCode.BIND_PHONE_INVALID to 5, twice.code to twice.ref?.line)
    }

    @Test
    fun aQuestionNeedsAHeadingAfterEveryChangeOfPhone() {
        assertEquals(emptyList(), rig.errors("$MORNING* Rain falls.\n$REPLY$end"))
        val next = rig.errors("$MORNING# PHONE: Nana, from 09:05\n$REPLY$end").single()
        assertEquals(ProblemCode.STORY_PHONE_UNSURE to 6, next.code to next.ref?.line)
        val visit = "% IF SEEN | yes\n# PHONE: Nana, from 09:05\n@ Ash\n09:06 Ash: Rain.\n% END\n"
        val back = rig.errors(MORNING + REPLY + visit + REPLY.replace("SEEN", "TWICE") + end).single()
        assertEquals(ProblemCode.STORY_PHONE_UNSURE to 13, back.code to back.ref?.line)
        assertContains(back.message, "heading")
    }

    @Test
    fun everyChatHasThePlayerInItAndNotTheOwner() {
        val (title, _) = rig.played(MORNING + end, cast = cast(chat("ash-kit", "Kit", "CHAT", "'ash', 'kit'")))
        assertEquals(
            listOf("self", "kit"),
            title.cast.threads
                .single()
                .members
                .map { it.value },
        )
    }

    /** Notes that somebody writes to oneself. Nobody else is in them, so cast.toml has to say that this is meant. */
    @Test
    fun aChatWithOneselfIsDeclared() {
        val notes = "# PHONE: Kit, from 09:00\n@ My notes\n09:01 ME: Milk.\n$end"
        for ((id, member) in listOf("kit-notes" to "'self'", "kit-notes" to "'kit'", "notes" to "'self'")) {
            assertEquals(
                emptyList(),
                rig.errors(notes, cast = cast(chat(id, "My notes", "CHAT", member))),
                "$id $member",
            )
        }
        val said = rig.errors(notes, cast = cast()).single()
        assertEquals(ProblemCode.STORY_PHONE_UNSURE to 3, said.code to said.ref?.line)
        assertContains(said.message, "members = ['self'] for notes")
        val own = notes.replace("My notes", "Kit")
        assertEquals(1, rig.errors(own, cast = cast(chat("kit", "Kit", "CHAT", "'kit'"))).size)
    }

    /** The id of a chat decides where it is, so a group for all of them must not begin like a phone. */
    @Test
    fun aGroupThatItsIdKeepsOnOnePhoneIsNamed() {
        val cast = cast(chat("kit-party", "GROUP · Party", "GROUP", "'ash', 'kit', 'joe'"))
        val kit = "# PHONE: Kit, from 09:00\n@ GROUP · Party\n09:01 Joe: Look.\n"
        val ash = "# PHONE: Ash, from 09:05\n@ GROUP · Party\n09:06 Joe: You too.\n"
        val fault = rig.errors(kit + ash + end, cast = cast).single()
        assertEquals(6, fault.ref?.line)
        assertContains(fault.message, "'kit-party'")
        assertContains(fault.message, "Rename the id")
    }

    @Test
    fun aGroupIsOpenedByItsMembers() {
        val cast = cast(chat("crew", "GROUP · Crew", "GROUP", "'self', 'ash', 'kit'"))
        val ash = "# PHONE: Ash, from 09:00\n@ GROUP · Crew\n09:01 Kit: Look.\n"
        val joe = "# PHONE: Joe, from 09:05\n@ GROUP · Crew\n"
        val fault = rig.errors("$ash${joe}09:06 Kit: Hello.\n09:07 Kit: You?\n$end", cast = cast).single()
        assertEquals(ProblemCode.STORY_PHONE_UNSURE to 6, fault.code to fault.ref?.line)
        assertContains(fault.message, "'joe' is not in")
        assertEquals(emptyList(), rig.errors("$ash* Kit added Joe\n${joe}09:06 Kit: Hello.\n$end", cast = cast))
        assertEquals(emptyList(), rig.errors("$ash$joe* Kit added Joe\n09:06 Kit: Hello.\n$end", cast = cast))
        assertEquals(1, rig.errors("$ash* Kit added Nobody\n${joe}09:06 Kit: Hello.\n$end", cast = cast).size)
    }

    /** The chat of every message in turn. */
    private fun EpisodePack.chats(): List<String?> {
        var chat: String? = null
        return ops.mapNotNull { op ->
            if (op is Op.Enter) chat = (op.context as? OpContext.InThread)?.id?.value
            chat.takeIf { op is Op.Say }
        }
    }

    private fun chat(
        id: String,
        written: String,
        kind: String,
        members: String,
        title: String = "Kit",
    ) = "{ id = '$id', written = '$written', title = '$title', kind = '$kind', host = 'chat', members = [$members] }"

    private fun cast(vararg chats: String) =
        """
        contacts = [
            { id = 'self', name = 'ME', kind = 'ME' },
            { id = 'ash', name = 'Ash' },
            { id = 'kit', name = 'Kit' },
            { id = 'joe', name = 'Joe' },
        ]
        """.trimIndent() + "\nthreads = [${chats.joinToString()}]"
}
