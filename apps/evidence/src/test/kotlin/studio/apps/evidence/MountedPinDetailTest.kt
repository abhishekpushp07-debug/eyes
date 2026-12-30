package studio.apps.evidence

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.evidence.detail.DetailActions
import studio.apps.evidence.detail.EvidenceActions
import studio.apps.evidence.detail.EvidenceMedia
import studio.apps.evidence.detail.EvidenceModels
import studio.apps.evidence.detail.LocalPinPage
import studio.apps.evidence.detail.MountedPinDetail
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.ui.kit.StudioTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class MountedPinDetailTest {
    @Test
    fun viewerExistsOnlyWhileARealGrantHasAModel() {
        val grant = sampleInventory(ONE).single()
        var pin by mutableStateOf(grant)
        var available by mutableStateOf<String?>(null)
        var mounted: String? = null
        val lookedUp = mutableSetOf<String>()
        val models =
            EvidenceModels({ id ->
                lookedUp += id.value
                available
            }) { key ->
                DisposableEffect(key) {
                    mounted = key
                    onDispose { mounted = null }
                }
            }
        var links by mutableStateOf<EvidenceActions?>(null)
        withShell({ StudioTheme { MountedPinDetail(pin, DetailActions({}), links, null) } }) { view ->
            assertNull(mounted)
            assertTrue(lookedUp.isEmpty())
            links = EvidenceActions(media = EvidenceMedia(models))
            view.settleShell()
            assertEquals(setOf(grant.key), lookedUp)
            assertNull(mounted)
            available = "model"
            view.settleShell()
            assertEquals(available, mounted)
            lookedUp.clear()
            pin = grant.copy(key = "bookmark", player = true)
            view.settleShell()
            assertNull(mounted)
            assertTrue(lookedUp.isEmpty())
        }
    }

    @Test
    fun whatAPhaseShowsForAPinStandsBesideItsObjectAndNotOnOnesOwnPin() {
        val grant = sampleInventory(ONE).single()
        var pin by mutableStateOf(grant)
        val drawn = mutableSetOf<String>()
        val links = EvidenceActions(media = EvidenceMedia(EvidenceModels({ "model" }) { drawn += it }))
        withShell({
            CompositionLocalProvider(LocalPinPage provides { drawn += it.value }) {
                StudioTheme { MountedPinDetail(pin, DetailActions({}), links, null) }
            }
        }) { view ->
            assertEquals(setOf("model", grant.key), drawn)
            drawn.clear()
            pin = grant.copy(key = "bookmark", player = true)
            view.settleShell()
            assertEquals(emptySet(), drawn)
        }
    }

    @Test
    fun withdrawingTheSourceRemovesItsActionAndDisposesTheViewer() {
        val grant = sampleInventory(ONE).single()
        var open = false
        val models =
            EvidenceModels({ "model" }) {
                DisposableEffect(Unit) {
                    open = true
                    onDispose { open = false }
                }
            }
        var links by mutableStateOf<EvidenceActions?>(
            EvidenceActions(
                source = { { error("The withdrawn source must stay closed") } },
                media = EvidenceMedia(models),
            ),
        )
        withShell({ StudioTheme { MountedPinDetail(grant, DetailActions({}), links, null) } }) { view ->
            fun actions() = view.shellNodes().count { it.config.contains(SemanticsActions.OnClick) }
            assertTrue(open)
            assertEquals(BACK_AND_SOURCE, actions())
            val source = view.boardAction(Lexicons.defaults.text(LexKeys.EVIDENCE_SOURCE))
            links = null
            view.settleShell()
            assertTrue(!open)
            assertEquals(ONE, actions())
            assertFalse(source())
        }
    }

    private companion object {
        const val ONE = 1
        const val BACK_AND_SOURCE = 2
    }
}
