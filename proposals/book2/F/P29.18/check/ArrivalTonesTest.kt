package studio.ui.phone

import org.junit.Test
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.script.compiler.bind.SoundAsset
import studio.script.compiler.bind.SoundMap
import studio.script.compiler.bind.arrivalTones
import studio.ui.kit.tokens.Sounds
import studio.ui.phone.notify.AppTones
import studio.ui.phone.notify.AppTones.Arrival
import studio.ui.phone.notify.AppTones.Source
import studio.ui.phone.notify.NoticeHaptic
import studio.ui.phone.notify.NoticeKind
import studio.ui.phone.notify.NotifyCues
import studio.ui.phone.notify.Ringer
import studio.ui.phone.notify.Situation
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** Bind synthetic decoded values and hand only checked results to the phone in this harness. */
@Suppress("MagicNumber")
class ArrivalTonesTest {
    private val cue = SoundAsset("arrival.ogg", 1f)
    private val catalog = SoundMap(
        cues = (Sounds.all + "arrival").associateWith { cue },
        beds = mapOf("room" to SoundAsset("room.ogg", 1f)),
        tension = null,
        contacts = emptyMap(),
    )

    @Test fun omittedMappingsInheritAndAllStudioKeysResolve() {
        val defaults = assertNotNull(catalog.arrivalTones().getOrNull())
        assertEquals(emptyMap(), defaults.apps)
        assertEquals(emptyMap(), defaults.contacts)
        assertNull(defaults.stranger)
        for (id in Sounds.all) assertEquals(id, catalog.arrivalTones(stranger = id).getOrNull()?.stranger)
    }

    @Test fun unknownCuesIncludeStageAliasesAndBedsAndNeverProducePartialMappings() {
        val config = catalog.copy(contacts = mapOf("friend" to "fx.glitch"))
        val result = config.arrivalTones(mapOf("inbox" to "room", "chat" to "missing"), "missing")
        assertNull(result.getOrNull())
        val errors = result.problemsOrEmpty()
        assertEquals(List(3) { ProblemCode.BIND_CUE_UNKNOWN }, errors.map { it.code })
        assertEquals(List(3) { SourceRef("sounds.toml", 1) }, errors.map { it.ref })
    }

    @Test fun malformedKeysAndBlankReferencesFailBeforeInstallation() {
        val config = catalog.copy(contacts = mapOf("Bad ID" to "none"))
        val result = config.arrivalTones(mapOf("bad.id" to ""))
        assertNull(result.getOrNull())
        assertEquals(
            listOf(ProblemCode.ID_INVALID, ProblemCode.ID_INVALID, ProblemCode.BIND_CUE_UNKNOWN),
            result.problemsOrEmpty().map { it.code },
        )
    }

    @Test fun typedBindingsReachPhoneAndPreserveExplicitSilence() {
        val contacts = mutableMapOf("friend" to Sounds.pin, "muted" to "none")
        val apps = mutableMapOf("inbox" to "arrival")
        val config = catalog.copy(contacts = contacts)
        val bound = assertNotNull(config.arrivalTones(apps, Sounds.call).getOrNull())
        apps.clear()
        contacts.clear()
        val received = mutableListOf<String>()
        val pulses = mutableListOf<NoticeHaptic>()
        val tones = AppTones.create(3, config.cues.keys, bound.contacts, bound.apps, bound.stranger)
        val live = assertNotNull(tones.getOrNull()).resume(-1, received::add, pulses::add)
        val normal = NotifyCues().resolve(NoticeKind.DIRECT, Situation.ELSEWHERE, Ringer.NORMAL)
        val message = Arrival(0, Source.MESSAGES, AppId("inbox"), ContactId("friend"))
        live.arrive(message.copy(fresh = true), 0) { normal }
        live.arrive(message.copy(order = 1), 1) { normal }
        live.arrive(message.copy(order = 2, sender = ContactId("muted")), 2) { normal }
        live.arrive(message.copy(order = 3, sender = null), 3) { normal }
        assertEquals(listOf(Sounds.call, Sounds.pin, "arrival"), received)
        assertEquals(List(4) { NoticeHaptic.PAIR }, pulses)
    }
}
