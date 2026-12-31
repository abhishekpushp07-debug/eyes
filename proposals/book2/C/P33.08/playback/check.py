"""Run the synthetic playback checks with caller-verified Kotlin inputs."""
from pathlib import Path
import os
import subprocess
import sys
from tempfile import TemporaryDirectory


def prepare(out, item, world, emit, director):
    inputs = (item, world, emit, director)
    if [p.name for p in inputs] != ["Item.kt", "World.kt", "Emit.kt", "Director.kt"]:
        raise SystemExit("Expected Item.kt World.kt Emit.kt Director.kt in order")
    item, world, emit, director = (p.read_text(encoding="utf-8") for p in inputs)
    start = world.index("public data class EpisodeKey(")
    key = world[start:world.index("\n)", start) + 2]
    rows = item[item.index("public sealed interface Item"):item.index("    public data class PinDrop")] + "}\n"
    rows = rows.replace("PersistentList<String>", "List<String>").replace(".toPersistentList()", ".toList()")
    (out / "Item.kt").write_text("""package studio.engine.world
import studio.kernel.*
import studio.script.model.ir.*
public typealias Ctx = OpContext
""" + key + "\n" + rows)
    (out / "Emit.kt").write_text("""package studio.engine.vm
import studio.engine.world.*
""" + emit[emit.index("public data class MediaOrigin"):emit.index("    public data class PinGranted")] + "}\n")
    beats = director[director.index("    public class ThreadBeats"):]
    (out / "Director.kt").write_text("""package studio.engine.director
import studio.kernel.ThreadId
public class DirectorState {
""" + beats.replace("PersistentList<String>", "List<String>"))


if __name__ == "__main__":
    if len(sys.argv) != 15:
        raise SystemExit("Expected compiler slice, classpath directory, four engine inputs and eight Kotlin sources")
    host, lib, *files = map(Path, sys.argv[1:])
    jars = sorted(lib.glob("*.jar"))
    kotlin = sorted(host.glob("*.kt"))
    if not jars or len(kotlin) != 26:
        raise SystemExit("Supply the prepared 26-file event slice and isolated Kotlin and JUnit classpath")
    cp = os.pathsep.join(map(str, jars))
    with TemporaryDirectory() as scratch:
        out = Path(scratch)
        prepare(out, *files[:4])
        java = ["java", "-XX:+UseSerialGC", "-XX:TieredStopAtLevel=1", "-XX:ActiveProcessorCount=1",
                "-Xmx380m", "-XX:-UsePerfData", "-Djava.awt.headless=true", f"-Djava.io.tmpdir={out}"]
        classes = out / "classes"
        command = [*java, "-cp", cp, "org.jetbrains.kotlin.cli.jvm.K2JVMCompiler", "-Werror", "-no-stdlib",
                   "-no-reflect", "-jvm-target", "17", "-classpath", cp, "-d", classes,
                   *kotlin, *sorted(out.glob("*.kt")), *files[4:]]
        result = subprocess.run(command)
        if result.returncode:
            raise SystemExit(result.returncode)
        raise SystemExit(subprocess.run([*java, "-cp", f"{classes}{os.pathsep}{cp}", "org.junit.runner.JUnitCore",
                                         "studio.engine.session.StreamPlaybackTest"]).returncode)
