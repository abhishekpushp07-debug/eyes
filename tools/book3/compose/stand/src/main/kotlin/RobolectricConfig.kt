@file:Suppress("PackageDirectoryMismatch", "unused")

package org.robolectric.annotation

annotation class Config(val sdk: IntArray = [], val qualifiers: String = "") {
    companion object {
        const val NEWEST_SDK: Int = -3
    }
}
