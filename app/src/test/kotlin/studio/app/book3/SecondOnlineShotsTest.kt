package studio.app.book3

import org.junit.After
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.test.Test
import kotlin.test.assertEquals

private const val BEFORE_THE_WORD = 4
private const val NOTICE = "Train to Norrby"

/** Her answer takes longer than this many looks at the phone. */
private const val SOON = 4
private const val SMALL = 1f
private const val LARGE = 2f
private const val FIRST = "Papa's in Norrby with the key in his trousers. There's a spare."

/** The second "online" as it looks to somebody who sees it for the first time, on the smallest phone. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h568dp-mdpi")
internal class SecondOnlineShotsTest {
    private val under = listOf("online", "online, on another device")

    @After
    fun anyPhone() = RuntimeEnvironment.setFontScale(SMALL)

    /** Both sizes of the letters and both lights, at the end of the road that he comes himself: one press after the other. */
    @Test
    fun theMomentInEveryLight() {
        for (letters in listOf(SMALL, LARGE)) {
            RuntimeEnvironment.setFontScale(letters)
            for (dark in listOf(false, true)) {
                EveningPhone("en").use { phone ->
                    phone.until(BEFORE_THE_WORD)
                    phone.show("chat", dark)
                    phone.toTheKey("No reason")
                    phone.untilNothingLiesOverIt(NOTICE)
                    phone.save("second-moment-$letters-${if (dark) "dark" else "light"}")
                    assertEquals("The spare key is under", phone.written(KEY_WORDS))
                    assertEquals(under, phone.underTheName())
                    phone.buttonsAreWhole()
                }
            }
        }
    }

    /** The first time, at 18:20: his message leaves, and there is somebody else. */
    @Test
    fun theFirstTimeItComesWithHisMessage() {
        for (letters in listOf(SMALL, LARGE)) {
            RuntimeEnvironment.setFontScale(letters)
            EveningPhone("en").use { phone ->
                phone.untilHeSays(FIRST)
                phone.show("chat", dark = false)
                phone.untilNothingLiesOverIt(NOTICE)
                assertEquals(listOf("online"), phone.underTheName())
                phone.asInLife()
                phone.press("Send")
                repeat(SOON) { if (phone.underTheName() != under) phone.settle() }
                phone.save("second-at-18-20-$letters")
                assertEquals(under, phone.underTheName())
            }
        }
    }
}
