package studio.ui.phone

import java.awt.Color
import java.awt.Font
import java.awt.Rectangle
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.kernel.AppId
import studio.kernel.PlaceId
import studio.script.model.WatchAppearance
import studio.ui.phone.shell.Overlay
import studio.ui.phone.shell.OverlayOwner
import studio.ui.phone.shell.PhoneAction
import studio.ui.phone.shell.PhoneReducer
import studio.ui.phone.shell.PhoneUiState
import studio.ui.phone.shell.WatchSkin
import studio.ui.phone.shell.WatchSurface

/** Headless JVM illustration of a game prop. Device screenshot review is separate. */
class WatchSkinShotsTest {
    private val frame = BufferedImage(360, 228, BufferedImage.TYPE_INT_RGB)
    private val indicator = Rectangle(320, 10, 16, 16)
    private val space = Rectangle(85, 183, 190, 34)

    private fun draw(skin: WatchSkin) = draw(WatchSurface.Frame(skin.spaceBarLabel ?: "Space", skin.indicatorId))

    private fun draw(skin: WatchSurface.Frame): IntArray {
        val g = frame.createGraphics()
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
            g.color = Color(0xe6eaf1)
            g.fillRect(0, 0, frame.width, frame.height)
            g.color = Color(0x1a273b)
            g.fillRect(0, 0, frame.width, 36)
            g.color = Color.WHITE
            g.font = Font(Font.SANS_SERIF, Font.BOLD, 13)
            g.drawString("09:41", 18, 23)
            skin.indicatorId?.let {
                check(it == "dot")
                g.color = Color(0xffb75a)
                g.fillOval(322, 12, 12, 12)
            }
            fun key(x: Int, y: Int, width: Int, label: String) {
                g.color = Color.WHITE
                g.fillRoundRect(x, y, width, 34, 10, 10)
                g.color = Color(0x213149)
                g.drawString(label, x + (width - g.fontMetrics.stringWidth(label)) / 2, y + 22)
            }
            for ((row, letters) in listOf("QWERTYUIOP", "ASDFGHJKL", "ZXCVBNM").withIndex()) {
                val offset = (frame.width - letters.length * 35 + 5) / 2
                letters.forEachIndexed { i, letter -> key(offset + 35 * i, 54 + 43 * row, 30, letter.toString()) }
            }
            key(8, space.y, 69, "123")
            key(space.x, space.y, space.width, skin.spaceBarLabel)
            key(283, space.y, 69, "Return")
        } finally {
            g.dispose()
        }
        return frame.getRGB(0, 0, frame.width, frame.height, null, 0, frame.width)
    }

    private fun capture(name: String) {
        val folder = System.getProperty("watch.shots") ?: return
        check(ImageIO.write(frame, "png", File(folder, "$name.png")))
    }

    @Test
    fun onlyTheSpaceBarAndStatusMarkChangeAndBothClearOnTheSameSurface() {
        val mini = WatchAppearance("Mini", "dot", clean = listOf("notes"))
        val plain = draw(WatchSkin.Plain)
        val watched = draw(WatchSkin.resolve(mini, "chat", true))
        capture("watched")
        var hasLabel = false
        var hasIndicator = false
        for (i in plain.indices) {
            if (plain[i] == watched[i]) continue
            val x = i % frame.width
            val y = i / frame.width
            when {
                space.contains(x, y) -> hasLabel = true
                indicator.contains(x, y) -> hasIndicator = true
                else -> error("Unexpected decoration at $x,$y")
            }
        }
        assertTrue(hasLabel && hasIndicator)
        assertArrayEquals(plain, draw(WatchSkin.resolve(mini, "notes", true)))
        capture("clean")
        assertArrayEquals(watched, draw(WatchSkin.resolve(mini, "chat", true)))
        assertArrayEquals(plain, draw(WatchSkin.resolve(mini, "chat", false)))
    }

    @Test
    fun shellCoverAndLockRetireTheVisitEvenWhenTheAppStaysOnTheStack() {
        val phone = WatchSurface("Space")
        val mini = WatchAppearance("Mini", "dot", clean = listOf(AppId("notes")))
        val plain = draw(WatchSkin.Plain)
        val watched = draw(WatchSkin.Watched("Mini", "dot"))
        val foreground = phone.resume<String>()
        var state = PhoneUiState<String>(locked = false)
        fun commit(action: PhoneAction<String>, expected: IntArray): WatchSurface.Visit? {
            state = PhoneReducer.reduce(state, action)
            val visit = foreground.bind(state, mini, active = true, legacyLabel = "Mini")
            assertArrayEquals(expected, draw(phone.frame))
            return visit
        }

        val old = checkNotNull(commit(PhoneAction.OpenApp(AppId("chat"), "inbox"), watched))
        val cover = Overlay("sheet", required = true, coversContext = true, owner = OverlayOwner())
        assertNull(commit(PhoneAction.ShowOverlay(cover), plain))
        old.update(true)
        assertArrayEquals(plain, draw(phone.frame))
        assertNull(commit(PhoneAction.HideOverlay(cover.key, OverlayOwner()), plain))
        assertNull(commit(PhoneAction.Lock, plain))
        assertNull(commit(PhoneAction.HideOverlay(cover.key, cover.owner), plain))
        assertNull(commit(PhoneAction.EnterScene(PlaceId("room")), plain))
        assertNull(commit(PhoneAction.Unlock, plain))
        val back = checkNotNull(commit(PhoneAction.LeaveScene, watched))
        old.interrupt()
        assertArrayEquals(watched, draw(phone.frame))
        commit(PhoneAction.ShowOverlay(cover.copy(pinned = true)), watched)
        commit(PhoneAction.OpenApp(AppId("notes"), "list"), plain)
        back.update(true)
        assertArrayEquals(plain, draw(phone.frame))
        assertNull(commit(PhoneAction.Home, plain))
    }

    @Test
    fun delayedUpdatesCannotRepaintAnInterruptedKeyboardOrEraseItsSuccessor() {
        val mini = WatchAppearance("Mini", "dot", clean = listOf("notes"))
        val phone = WatchSurface("Space")
        val plain = draw(WatchSurface.Frame("Space", null))
        assertArrayEquals(plain, draw(WatchSkin.Plain))
        val watched = draw(WatchSkin.Watched("Mini", "dot"))
        val old = phone.show("chat", mini, legacyLabel = "Mini", active = true)
        assertArrayEquals(watched, draw(phone.frame))
        old.interrupt()
        old.update(true)
        assertArrayEquals(plain, draw(phone.frame))
        capture("interrupted")

        val clean = phone.show("notes", mini, legacyLabel = "Mini", active = true)
        assertArrayEquals(plain, draw(phone.frame))
        val back = phone.show("chat", mini, legacyLabel = "Mini")
        old.update(true)
        assertArrayEquals(plain, draw(phone.frame))
        back.update(true)
        clean.interrupt()
        old.update(false)
        assertArrayEquals(watched, draw(phone.frame))
        capture("returned")
    }
}
