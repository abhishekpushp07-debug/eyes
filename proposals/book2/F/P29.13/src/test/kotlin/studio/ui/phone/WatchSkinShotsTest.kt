package studio.ui.phone

import java.awt.Color
import java.awt.Font
import java.awt.Rectangle
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.script.model.WatchAppearance
import studio.ui.phone.shell.WatchSkin

/** Headless JVM illustration of a game prop. Device screenshot review is separate. */
class WatchSkinShotsTest {
    private val frame = BufferedImage(360, 228, BufferedImage.TYPE_INT_RGB)
    private val indicator = Rectangle(320, 10, 16, 16)
    private val space = Rectangle(85, 183, 190, 34)

    private fun draw(skin: WatchSkin): IntArray {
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
            key(space.x, space.y, space.width, skin.spaceBarLabel.orEmpty())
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
}
