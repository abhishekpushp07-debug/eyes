// Prints what a unit test of an Android module runs with, so that it can run again without Gradle.
gradle.allprojects {
    tasks.withType<Test>().configureEach {
        if (name == "testDebugUnitTest" || name == "test") {
            val out = rootProject.layout.buildDirectory.file("cut-${path.replace(':', '_')}.txt").get().asFile
            doFirst {
                out.parentFile.mkdirs()
                out.writeText((listOf(jvmArgs.orEmpty().joinToString(" ") + " " + systemProperties.map { "-D${it.key}=${it.value}" }.joinToString(" ")) + classpath.files.map { it.path }).joinToString("\n"))
            }
        }
    }
}
