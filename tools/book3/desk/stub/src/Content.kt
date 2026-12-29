package android.content

import android.content.pm.ApplicationInfo

open class Context {
    val applicationInfo = ApplicationInfo()
    fun <T : Any> getSystemService(type: Class<T>): T? = null
}
