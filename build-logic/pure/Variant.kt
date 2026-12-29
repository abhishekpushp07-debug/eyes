package com.android.build.api.variant

import com.android.build.api.artifact.Artifacts
import org.gradle.api.file.RegularFile
import org.gradle.api.provider.Provider
import org.gradle.api.provider.SetProperty

/** Only the names that build-logic touches, for a computer that cannot reach Google's repository. Nothing here ever runs. */
interface AndroidComponentsExtension {
    val sdkComponents: SdkComponents
}

interface SdkComponents {
    val bootClasspath: Provider<List<RegularFile>>
}

interface ApplicationAndroidComponentsExtension : AndroidComponentsExtension {
    fun selector(): VariantSelector

    fun onVariants(
        selector: VariantSelector,
        callback: (ApplicationVariant) -> Unit,
    )
}

interface VariantSelector {
    fun withBuildType(type: String): VariantSelector
}

interface ApplicationVariant {
    val name: String
    val artifacts: Artifacts
    val packaging: Packaging
}

interface Packaging {
    val jniLibs: NativePackaging
}

interface NativePackaging {
    val excludes: SetProperty<String>
}
