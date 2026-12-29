@file:Suppress("PackageDirectoryMismatch", "unused")

package org.robolectric

import org.junit.runners.BlockJUnit4ClassRunner

/** An ordinary JUnit run. */
class RobolectricTestRunner(type: Class<*>) : BlockJUnit4ClassRunner(type)
