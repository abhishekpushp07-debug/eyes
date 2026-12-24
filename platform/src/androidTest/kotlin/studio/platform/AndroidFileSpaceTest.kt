@file:Suppress("DEPRECATION")

package studio.platform

import android.test.AndroidTestCase

public class AndroidFileSpaceTest : AndroidTestCase() {
    public fun testPrivateDirectoryHonoursTheFileContract() {
        verifyStorage(context)
    }
}
