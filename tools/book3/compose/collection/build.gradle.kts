plugins { id("org.jetbrains.kotlin.multiplatform") }

val sources = configurations.create("sources")
dependencies {
    for (part in listOf("collection", "annotation")) sources("org.jetbrains.compose.$part-internal:$part-js:1.7.3:sources@jar")
}
val unpack =
    tasks.register<Sync>("unpack") {
        from({ sources.map(::zipTree) })
        include("**/*.kt")
        // On `expect` fields without a value the compiler of today refuses these two annotations.
        val refused = Regex(" *@Jvm(Field|Synthetic)( //.*)?")
        inputs.property("refused", refused.pattern)
        filesMatching("commonMain/**/*SparseArray*.kt") { filter { line -> if (line.matches(refused)) "" else line } }
        into(layout.buildDirectory.dir("unpacked"))
    }

kotlin {
    jvmToolchain(libs.versions.jvm.get().toInt())
    jvm()
    compilerOptions.optIn.addAll("kotlin.contracts.ExperimentalContracts", "kotlin.ExperimentalMultiplatform")
    fun parts(vararg names: String) = files(names.map { name -> unpack.map { it.destinationDir.resolve(name) } })
    sourceSets.commonMain { kotlin.srcDirs(parts("commonMain")) }
    sourceSets.jvmMain {
        kotlin.srcDirs(parts("jbMain", "jsNativeMain", "nonJvmMain"), "src")
        dependencies { implementation("org.jetbrains.kotlinx:atomicfu:0.23.2") }
    }
}
