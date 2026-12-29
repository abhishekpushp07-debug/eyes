package studio.ui.phone

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.script.compiler.bind.SoundsBinding
import studio.script.compiler.bind.arrivalTones
import studio.ui.kit.tokens.Sounds
import studio.ui.phone.notify.AppTones
import studio.ui.phone.notify.AppTones.Arrival
import studio.ui.phone.notify.AppTones.Source
import studio.ui.phone.notify.NoticeKind
import studio.ui.phone.notify.NotifyCues
import studio.ui.phone.notify.Ringer
import studio.ui.phone.notify.Situation
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@Suppress("MagicNumber")
class SoundReaderTest {
    @get:Rule val folder = TemporaryFolder()

    private fun read(toml: String, vararg used: String) =
        folder.root.toPath().let { root ->
            root.resolve("sounds.toml").toFile().writeText(toml)
            SoundsBinding.read(root, used.toList())
        }

    @Test fun missingFileInheritsDefaultsAndStagesRetainTheirAliases() {
        val result = SoundsBinding.read(folder.root.toPath(), listOf("fx.glitch", "none"))
        val map = assertNotNull(result.getOrNull())
        assertEquals(Sounds.all.toSet(), map.cues.keys)
        assertNull(map.overrides)
        assertEquals(emptyMap(), map.apps)
        assertNull(map.stranger)
    }

    @Test fun decodedMappingsReachThePhoneWithPrecedenceAndSilence() {
        val result = read(
            """
            stranger = "ui.call"
            [contact]
            friend = "ui.pin"
            muted = "none"
            [app]
            inbox = "ui.right"
            """.trimIndent(),
        )
        val map = assertNotNull(result.getOrNull())
        assertEquals(setOf("app", "contact", "stranger"), map.overrides?.keys)
        val bound = assertNotNull(map.arrivalTones().getOrNull())
        val tones = AppTones.create(5, map.cues.keys, bound.contacts, bound.apps, bound.stranger)
        val heard = mutableListOf<String>()
        val live = assertNotNull(tones.getOrNull()).resume(-1, heard::add) {}
        val normal = NotifyCues().resolve(NoticeKind.DIRECT, Situation.ELSEWHERE, Ringer.NORMAL)
        val message = Arrival(0, Source.MESSAGES, AppId("inbox"), ContactId("friend"))
        live.arrive(message.copy(fresh = true), 0) { normal }
        live.arrive(message.copy(order = 1), 1) { normal }
        live.arrive(message.copy(order = 2, sender = ContactId("muted")), 2) { normal }
        live.arrive(message.copy(order = 3, sender = null), 3) { normal }
        assertEquals(listOf(Sounds.call, Sounds.pin, Sounds.right), heard)
    }

    @Test fun unknownReferencesRejectTheWholeFileWhileStageAliasesRemainLegal() {
        val result = read(
            """
            stranger = "missing"
            [app]
            inbox = "room-tone"
            [contact]
            friend = "fx.glitch"
            """.trimIndent(),
            "fx.glitch", "unregistered",
        )
        assertNull(result.getOrNull())
        val errors = result.problemsOrEmpty()
        assertEquals(List(4) { ProblemCode.BIND_CUE_UNKNOWN }, errors.map { it.code })
        assertEquals(List(4) { SourceRef("sounds.toml", 1) }, errors.map { it.ref })
    }

    @Test fun wrongShapesAreRejectedBeforeBinding() {
        for (bad in listOf("app = 3", "app.inbox = false", "contact.friend = [1]", "stranger = {}", "typo = 1")) {
            val result = read(bad)
            assertNull(result.getOrNull(), bad)
            assertEquals(ProblemCode.ASSET_INVALID, result.problemsOrEmpty().single().code, bad)
        }
    }

    @Test fun literalDottedIdsAndBlankCuesNeverInstall() {
        val result = read("app.\"bad.key\" = \"none\"\nstranger = \"\"")
        assertNull(result.getOrNull())
        assertEquals(
            listOf(ProblemCode.ID_INVALID, ProblemCode.BIND_CUE_UNKNOWN),
            result.problemsOrEmpty().map { it.code },
        )
    }
}
