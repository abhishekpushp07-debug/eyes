package studio.script.compiler

import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.ProblemCode
import studio.kernel.ThreadId
import studio.script.compiler.ast.Item
import studio.script.compiler.lex.Lexer
import studio.script.compiler.parse.EpisodeParser
import studio.script.compiler.resolve.Context
import studio.script.compiler.resolve.ContextResolver
import studio.script.compiler.resolve.ResolveEpisodes
import studio.script.compiler.sem.ChoiceContext
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.testkit.Fixtures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class ContextResolverTest {
    @Test
    fun mainStoryResolvesSceneLedgerAndBranchInheritance() {
        val fixture = AstFixture.load()
        val source = fixture.source
        val ledger = source.manifest.apps.single { it.kind == "ledger" }
        val resolved =
            fixture.episodes.associate { episode ->
                val checked = ContextResolver.resolve(episode, source.manifest, source.cast)
                assertTrue(checked.warnings.isEmpty(), checked.warnings.toString())
                episode.number to checked.value
            }
        val intro = resolved.getValue(FOUR).filterKeys { it.line < FIRST_THREAD }
        assertEquals(SCENE_SIZE, intro.size)
        val named = intro.entries.single { it.key.line == FOUR }
        assertEquals(Context.InThread(ThreadId("group-court-room-6")), named.value)
        assertTrue((intro - named.key).values.all { it == Context.InScene })
        assertEquals(
            Context.InApp(ledger.id),
            resolved
                .getValue(THREE)
                .entries
                .single { it.key.line == CHOICE }
                .value,
        )
        val scene = resolved.getValue(FIVE).entries.single { it.key.line == TRANSITION_MESSAGE }
        assertEquals(Context.InThread(ThreadId("kunal-sethi")), scene.value)
        val proof = resolved.getValue(FIVE).entries.single { it.key.line == TRANSITION_MESSAGE.inc() }
        assertEquals(scene.value, proof.value)
        val otherBranch = resolved.getValue(FIVE).entries.single { it.key.line == ALTERNATIVE }
        assertEquals(Context.InScene, otherBranch.value)
        val raw = Fixtures.read("titles/tareekh/${scene.key.file}")
        val parsed = assertNotNull(EpisodeParser.parse(Lexer.lines(raw), scene.key.file).getOrNull())
        assertNotNull(parsed.items.single { it.line == TRANSITION_MESSAGE }.thread)
    }

    @Test
    fun unresolvedGroupContactsPointToTheAuthoredEvent() {
        val manifest = AstFixture.load("titles/_fixtures/mini").source.manifest
        val player = Contact(ContactId("self"), "ME", kind = ContactKind.ME)
        val host = Contact(ContactId("host"), "Rae Hill", aliases = listOf("~Host"))
        val cast = Cast(listOf(player, host, Contact(ContactId("guest"), "Rae Ong")))
        val text =
            """
            = EP 1 | One | 1 Jan 2028 | Test
            * 07:31 · +91 ••••• ••001 ~Host added you
            * Rae Hill created this group · You, host, Rae, Stranger
            * Missing added guest
            * ~Host removed Unknown
            * Nobody joined using this group's invite link
            * Absent left
            * NotInCast · online
            """.trimIndent()
        val ast = assertNotNull(AstFixture.parse(text).getOrNull())
        val resolved = ResolveEpisodes.resolve(listOf(ast), manifest, cast)
        val unknown = resolved.problems.filter { it.code == ProblemCode.SEMANTIC_CONTACT_UNKNOWN }
        val events = ast.items.filterIsInstance<Item.Event>()
        val expected = listOf("Rae", "Stranger", "Missing", "Unknown", "Nobody", "Absent")
        assertEquals(expected, unknown.map { it.message.substringAfter("'").substringBefore("'") })
        val refs = expected.map { name -> events.single { name in it.text }.ref }
        assertEquals(refs, unknown.map { it.ref })
    }

    @Test
    fun messagesLeaveTheDayPageOnlyWithAnUnambiguousDirectChat() {
        val source = AstFixture.load("titles/_fixtures/mini").source
        val text =
            """
            = EP 1 | One | 1 Jan 2028 | Test
            * Loans · your day page
            10:00 Kit: No chat
            10:01 Nell: Hello
            ? Answer
            - [ok] Yes
            """.trimIndent()
        val ast = assertNotNull(AstFixture.parse(text).getOrNull())
        val checked = ContextResolver.resolve(ast, source.manifest, source.cast)
        val messages = ast.items.filterIsInstance<Item.Message>()
        assertEquals(messages.first().ref, checked.warnings.single().ref)
        assertEquals(ProblemCode.SEMANTIC_CONTEXT_LEAK, checked.warnings.single().code)
        assertEquals(Context.InThread(ThreadId("nell")), checked.value[messages.last().ref])
        assertEquals(checked.value[messages.last().ref], checked.value[ast.items.last().ref])
    }

    @Test
    fun aMessageAfterASceneFindsAnSmsOrUnknownNumberChat() {
        val manifest = AstFixture.load("titles/_fixtures/mini").source.manifest
        val player = Contact(ContactId("self"), "ME", kind = ContactKind.ME)
        val caller = Contact(ContactId("caller"), "Caller")
        val id = ThreadId("caller")
        val text =
            """
            = EP 1 | One | 1 Jan 2028 | Test
            10:00 Caller: Hello
            """.trimIndent()
        val ast = assertNotNull(AstFixture.parse(text).getOrNull())
        val message = ast.items.filterIsInstance<Item.Message>().single()
        for (kind in listOf(ThreadKind.SMS, ThreadKind.UNKNOWN_NUMBER)) {
            val thread = ThreadDef(id, "Caller", kind, "Caller", AppId("messages"), listOf(player.id, caller.id))
            val cast = Cast(listOf(player, caller), listOf(thread))
            val checked = ContextResolver.resolve(ast, manifest, cast)
            assertTrue(checked.warnings.isEmpty())
            assertEquals(Context.InThread(id), checked.value[message.ref])
        }
    }

    @Test
    fun inferredChatDoesNotCaptureAnUnrelatedQuestionAfterTheBranch() {
        val source = AstFixture.load("titles/_fixtures/mini").source
        val text =
            """
            = EP 1 | One | 1 Jan 2028 | Test
            % IF X | First
            10:00 Nell: Hello
            % END
            ? Choose
            - [ok] Yes
            """.trimIndent()
        val ast = assertNotNull(AstFixture.parse(text).getOrNull())
        val checked = ContextResolver.resolve(ast, source.manifest, source.cast)
        assertTrue(checked.warnings.isEmpty())
        val message = ast.items.filterIsInstance<Item.Message>().single()
        assertEquals(Context.InThread(ThreadId("nell")), checked.value[message.ref])
        val questions = ChoiceContext.resolve(ast, checked.value)
        assertEquals(Context.InScene, questions.values.single())
    }

    @Test
    fun warnsOnlyOnPlayableItemsInheritingAClosedBranchThread() {
        val source = AstFixture.load("titles/_fixtures/mini").source
        val text =
            """
            = EP 1 | One | 1 Jan 2028 | Test
            % IF X | First
            @ Nell
            % END
            * Notice
            ! Lock
            10:00 ME: Hi
            + P01 | Key | Receipt
            ? Reply
            - [ok] Test
            @ Files
            * Loans · your day page
            """.trimIndent()
        val ast = assertNotNull(AstFixture.parse(text).getOrNull())
        val checked = ContextResolver.resolve(ast, source.manifest, source.cast)
        assertEquals(THREE, checked.warnings.size)
        assertTrue(checked.warnings.all { it.code == ProblemCode.SEMANTIC_CONTEXT_LEAK })
        val message = ast.items.filterIsInstance<Item.Message>().single()
        assertEquals(Context.InThread(ThreadId("nell")), checked.value[message.ref])
        val app = source.manifest.apps.single { it.kind == "ledger" }
        assertEquals(Context.InApp(app.id), checked.value[ast.items.last().ref])
    }

    private companion object {
        const val THREE = 3
        const val FOUR = 4
        const val FIVE = 5
        const val FIRST_THREAD = 37
        const val SCENE_SIZE = 21
        const val CHOICE = 172
        const val TRANSITION_MESSAGE = 143
        const val ALTERNATIVE = 150
    }
}
