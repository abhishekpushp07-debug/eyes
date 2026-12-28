package studio.ui.phone

import org.junit.Test
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.ProblemCode
import studio.ui.phone.notify.AppTones
import studio.ui.phone.notify.AppTones.Arrival
import studio.ui.phone.notify.AppTones.Cue
import studio.ui.phone.notify.AppTones.Source
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@Suppress("MagicNumber")
class AppTonesTest {
    private val app = AppId("inbox")
    private val contact = ContactId("one")
    private val chat = Arrival(0, Source.CHAT, AppId("chat"))
    private val message = Arrival(1, Source.MESSAGES, app)
    private val default = Cue("ui.notify", "soft")
    private val known = setOf("ui.notify", "ui.receive.other", "personal", "custom", "new")

    private fun tones(limit: Int = 5) = assertNotNull(AppTones.create(limit, known).getOrNull())

    @Test fun directArrivalsUseDistinctStudioCuesAndPatterns() {
        val session = tones()
        assertEquals(default, session.claim(chat, 0, default))
        assertEquals(Cue("ui.receive.other", "pair"), session.claim(message, 0, default))
    }

    @Test fun birthIsAnExceptionThenContactWinsOverAppAndExternalKeepsSystemCue() {
        val mutable = mutableMapOf(app to "custom")
        val session = assertNotNull(AppTones.create(5, known, mapOf(contact to "personal"), mutable, "new").getOrNull())
        mutable.clear()
        val from = message.copy(sender = contact)
        assertEquals("new", session.claim(from.copy(fresh = true), 0, default)?.sound)
        assertEquals("personal", session.claim(from.copy(order = 2), 1, default)?.sound)
        assertEquals("custom", session.claim(message.copy(order = 3), 2, default)?.sound)
        val external = from.copy(order = 4, source = Source.EXTERNAL, fresh = true)
        assertEquals(default, session.claim(external, 3, default))
    }

    @Test fun oneSlidingWindowCoversFiveArrivalsAcrossAppsAndTheSecondBoundary() {
        val session = tones(2)
        val sounds = listOf(900L, 999L, 1000L, 1300L, 1899L, 1900L, 1999L).mapIndexed { index, time ->
            val next = if (index % 2 == 0) chat else message
            session.claim(next.copy(order = index.toLong()), time, default)?.sound
        }
        assertEquals(listOf("ui.notify", "ui.receive.other", null, null, null, "ui.receive.other", "ui.notify"), sounds)
        assertNull(session.claim(message.copy(order = 7), 1500, default)?.sound)
    }

    @Test fun interruptedHandoffAndSuppressedArrivalsCannotBeReplayed() {
        val session = assertNotNull(AppTones.create(1, known, stranger = "new").getOrNull())
        val first = chat.copy(fresh = true)
        assertFailsWith<IllegalStateException> {
            assertEquals("new", session.claim(first, 5, default)?.sound)
            assertNull(session.claim(first, 5, default))
            error("interrupted")
        }
        assertNull(session.claim(message, 500, default)?.sound)
        assertNull(session.claim(first, 1100, default))
        assertNull(session.claim(message, 1100, default))
        assertEquals(default, session.claim(chat.copy(order = 2), 1100, default))
    }

    @Test fun silentAndVibrateChannelsStayMutedWithoutSpendingSoundBudget() {
        val session = tones(1)
        assertNull(session.claim(chat, 0, Cue(null, null)))
        assertEquals(Cue(null, "pair"), session.claim(message, 0, Cue(null, "soft")))
        assertEquals(default, session.claim(chat.copy(order = 2), 0, default))
        assertEquals(Cue(null, "soft"), tones(0).claim(chat, 0, default))
    }

    @Test fun unknownReferencesFailTogetherBeforeAnyInstallation() {
        val result = AppTones.create(1, known, mapOf(contact to "missing"), mapOf(app to "bad"), "typo")
        assertEquals(List(3) { ProblemCode.BIND_CUE_UNKNOWN }, result.problemsOrEmpty().map { it.code })
        assertNull(result.getOrNull())
    }
}
