package studio.build

import org.gradle.api.Project
import org.gradle.api.tasks.Exec
import org.gradle.kotlin.dsl.register

/** Read the finished gate's XML rather than running all journeys again. Missing evidence is a failure. */
public fun Project.installSliceCheck() {
    tasks.register<Exec>("sliceCheck") {
        group = "verification"
        description = "Verify every Book 1 fact and print outstanding phone measurements."
        dependsOn(":script:compiler:sliceFacts")
        mustRunAfter("gate")
        workingDir(rootDir)
        commandLine("python3", "-I", "tools/slice_check.py")
    }
}
