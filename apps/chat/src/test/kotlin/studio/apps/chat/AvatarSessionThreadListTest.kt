package studio.apps.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.CoroutineDispatcher
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.list.ListMotion
import studio.apps.chat.list.SessionListStyle
import studio.apps.chat.list.ThreadLabel
import studio.apps.chat.list.sessionThreadList
import studio.apps.chat.thread.sessionHeader
import studio.engine.session.TitleSession
import studio.kernel.AppId
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.AssetRef
import studio.script.model.pack.TitlePack
import studio.testkit.VirtualDirector
import studio.ui.kit.tokens.MotionTokens
import studio.ui.phone.plugin.ImageServices
import studio.ui.phone.plugin.ImageSlot
import studio.ui.phone.plugin.PhoneImage
import studio.ui.phone.plugin.SessionPhoneHost
import studio.ui.phone.shell.PhoneNavigator
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Synthetic digest length, measured row and header sizes in dp and pixels.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class AvatarSessionThreadListTest {
    private val fixture = MediaSessionFixture()
    private val id = AssetId("portrait")
    private val hash = "a".repeat(64)
    private val asset = AssetRef(id.value, "image", false, hash = hash)
    private val player = fixture.cast.contacts.single { it.kind == ContactKind.ME }
    private val sender = fixture.cast.contacts.single { it.kind == ContactKind.PERSON }
    private val peer = Contact(sender.id, sender.name, avatar = id)
    private val direct = fixture.cast.threads.single()
    private val plugin = ChatPlugin.fromManifest(direct.host, ChatKind.CHAT, fixture.cast.threads)
    private val label = ThreadLabel(direct.id, direct.kind, direct.title, id)

    private fun title(
        kind: ThreadKind = ThreadKind.CHAT,
        contacts: List<Contact> = listOf(player, peer),
        host: AppId = direct.host,
    ): TitlePack {
        val thread = ThreadDef(direct.id, direct.written, kind, direct.title, host, contacts.map { it.id })
        return fixture.title.copy(cast = Cast(contacts, listOf(thread)), assets = mapOf(id.value to hash))
    }

    @Test
    fun requiresAnExactDeclarationInTheVisibleDirectThread() {
        assertEquals(asset, plugin.avatarAsset(title(), label))
        assertNull(plugin.avatarAsset(title(), label.copy(avatar = null)))
        assertNull(plugin.avatarAsset(title(), label.copy(avatar = AssetId("other"))))
        assertNull(plugin.avatarAsset(title(host = AppId("elsewhere")), label))
        assertNull(plugin.avatarAsset(title(contacts = listOf(player, sender)), label))
        val extra = Contact(ContactId("second"), "Second", avatar = id)
        assertNull(plugin.avatarAsset(title(contacts = listOf(player, peer, extra)), label))
        assertNull(plugin.avatarAsset(title().copy(assets = mapOf(id.value to "invalid")), label))
        assertNull(plugin.avatarAsset(title().copy(assets = emptyMap()), label))
        listOf(ThreadKind.UNKNOWN_NUMBER, ThreadKind.GROUP, ThreadKind.APP).forEach { kind ->
            assertNull(plugin.avatarAsset(title(kind), label.copy(kind = kind)))
        }
    }

    @Test
    fun lateImageSharesTheServiceAndLeavesBothTargetsInPlace() {
        val title = title()
        val slot = DelayedImages()
        val time: MediaSession =
            VirtualDirector(
                { scope, clock ->
                    val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                    TitleSession(scope, title, fixture.pack, clock, dispatcher = dispatcher)
                },
                { it.state },
            )
        time.use {
            fixture.unlock(time)
            SessionPhoneHost(time.director, title, Routes, slot) {}.use { host ->
                val style = SessionListStyle(sampleStyle(), Color.Blue, ListMotion(MotionTokens.Reduced, Color.White))
                val scroll = LazyListState()
                withConversation(content = {
                    Column {
                        plugin.sessionHeader(host, direct.id, style.row)
                        plugin.sessionThreadList(host, scroll, style)
                    }
                }) { view ->
                    view.layoutChat()
                    assertEquals(setOf(asset to IntSize(80, 80), asset to IntSize(96, 96)), slot.requests)
                    val before = view.chatNodes().map { it.boundsInRoot }
                    assertTrue(slot.drawn.isEmpty())
                    slot.ready.value = true
                    view.layoutChat()
                    assertEquals(setOf(IntSize(40, 40), IntSize(48, 48)), slot.drawn)
                    assertEquals(before, view.chatNodes().map { it.boundsInRoot })
                }
            }
        }
    }

    private class DelayedImages :
        ImageServices,
        ImageSlot {
        override val images: ImageSlot get() = this
        val ready = mutableStateOf(false)
        val requests = mutableSetOf<Pair<AssetRef, IntSize>>()
        val drawn = mutableSetOf<IntSize>()

        @Composable
        @Suppress("ktlint:standard:function-naming") // Name from the public ImageSlot.
        override fun Image(
            asset: PhoneImage,
            sizePx: IntSize,
            modifier: Modifier,
            contentDescription: String?,
        ) {
            SideEffect {
                assertNull(contentDescription)
                requests += asset.ref to sizePx
            }
            if (ready.value) Box(modifier.background(Color.Blue).onSizeChanged { drawn += it })
        }

        override fun prefetch(
            asset: AssetRef,
            sizePx: IntSize,
        ) = error("Unexpected prefetch")
    }

    private object Routes : PhoneNavigator<ChatRoute, String> {
        override fun push(route: ChatRoute) = Unit

        override fun open(
            app: AppId,
            route: ChatRoute,
        ) = Unit

        override fun back() = Unit

        override fun home() = Unit

        override fun showSurface(request: String) = Unit
    }
}
