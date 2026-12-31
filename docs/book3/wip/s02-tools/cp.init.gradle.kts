// Writes down how Gradle would start the tests of a module, so that they can run again without it.
allprojects {
    tasks.withType<Test>().configureEach {
        val into = File(System.getenv("CP_DIR") ?: "/tmp", path.trim(':').replace(':', '-') + ".args")
        doFirst {
            val t = this as Test
            into.writeText(
                (t.allJvmArgs.filter { !it.startsWith("-javaagent") } + t.systemProperties.filter { it.value != null }.map { "-D${it.key}=${it.value}" } +
                    listOf("-cp", t.classpath.asPath)).joinToString("\n") { "\"" + it.replace("\\", "\\\\").replace("\"", "\\\"") + "\"" },
            )
            into.resolveSibling(into.name + ".dir").writeText(t.workingDir.path + "\n" + t.javaLauncher.get().executablePath)
        }
    }
}
