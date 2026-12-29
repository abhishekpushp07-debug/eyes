package com.android.build.api.variant

import org.gradle.api.file.FileCollection

/** Only here so that StudioQualityPlugin compiles; no pure module ever asks for it. */
abstract class AndroidComponentsExtension {
    abstract val sdkComponents: Sdk

    interface Sdk {
        val bootClasspath: FileCollection
    }
}
