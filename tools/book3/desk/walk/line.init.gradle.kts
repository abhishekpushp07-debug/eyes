// Writes down how Gradle would start the tests of the app, so that walk.sh can start one of them by itself and hold no build slot.
gradle.beforeProject {
    if (path != ":app") return@beforeProject
    afterEvaluate {
        tasks.register("walkLine") {
            val test = tasks.named<Test>("testDebugUnitTest")
            mustRunAfter(test)
            doLast {
                val task = test.get()
                val words = task.allJvmArgs.filterNot { it.startsWith("-javaagent") || it.startsWith("-Xmx") }
                file("${rootDir}/build/walk.args").writeText(
                    (words + listOf("-cp", task.classpath.files.filter { it.exists() }.joinToString(":")))
                        .joinToString("\n") { "\"" + it.replace("\\", "\\\\").replace("\"", "\\\"") + "\"" } + "\n",
                )
            }
        }
    }
}
