# P35.15 · Resume at the next away beat

Retain F's away shell across foreground changes. Under the single UI writer, capture once at the
first pause with the original departure, the current director's saved scene and the selected shell.
The host must supply the matching heading, beat count, already revealed count and notices from that
same occurrence. The shell exposes the frame and visible beats. It checks the departure number only
at reveal. Never reconstruct the binding by matching a heading or count.

Keep this binding for subsequent pause and resume calls. Supply a passive lookup of the current
frame for the selected player, episode, revision and occurrence, or null on uncertainty. Retire
before changing selection, even for a rollback, and discard queued input. Dismiss the exact recap
and heading before accepting play. Pass the displayed Playing instance and each committed beat
with its zero-based position within the away run. Do not advance presentation on refusal. The
director owns progress. Resolve a disagreement from the current writer before continuing.

This path is untimed. Keep clocks and ringing calls on their existing paths. F forbids a real-time
span across an away scene. After the writer commits the exit, let the existing return handle
the notices and phone. A resumed presenter never re-enters the shell or repeats set-down.

## Reproduce

Use Bash and JDK 21. BASE is the technical tree at 5318a2bce38e7d2a08aaed51390d89613e977155
with A proposals at dcf35ee8ab176c79344b4c4f4f901d785b99c16d and this addition, and F proposals
at 6a2c92051e65497d4e2c9d66af9a4f014bf782d0. LIB holds existing Kotlin 2.5.0 compiler, runtime
and test jars, JUnit 4.13.2 and Hamcrest Core 1.3. Use absolute paths and writable scratch RUN.
Use the technical attention enum, frozen list and notice constructors. Omit serialization from
the isolated place model. Compile the real scene director in a separate module for friend tests.

```bash
set -euo pipefail
mkdir -p "$RUN"
o=$(mktemp -d "$RUN/away.XXXXXXXX")
k="$BASE/kernel/src/main/kotlin/studio/kernel"
m="$BASE/script/model/src/main/kotlin/studio/script/model"
n="$BASE/ui/phone/src/main/kotlin/studio/ui/phone/notify/NotificationCenter.kt"
f="$BASE/proposals/book2/F"
a="$BASE/proposals/book2/A/P35.15"
places="$f/P30.02/script/model/src/main/kotlin/studio/script/model/Places.kt"
sed -n -e '/^package /p' -e '/^public enum class AttentionMode {/,/^}/p' "$m/TitleManifest.kt" > "$o/Mode.kt"
sed -n -e '/^package /p' -e '/^internal fun .*\.frozenList()/p' "$m/FrozenCollections.kt" > "$o/Frozen.kt"
sed '/^@file:/d; /import .*erializ/d; /@Serializable/d' "$places" > "$o/Places.kt"
sed -n -e '/^package /p' -e '/^internal data class Arrival</,/^)/p' \
    -e '/^internal data class NoticeGroup</,/^)/p' "$n" > "$o/Notices.kt"
cp=$(printf '%s:' "$LIB"/*.jar)
cp=${cp%:}
jvm=(java -Xmx384m -XX:+UseSerialGC -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -XX:-UsePerfData
     -Djava.io.tmpdir="$o")
kc=("${jvm[@]}" -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect -jvm-target 17)
core=("$k"/{Ids,Outcome,Problem,SourceRef,StoryTime}.kt "$o"/{Mode,Frozen,Places}.kt "$f"/P30.04/engine/src/main)
phone=("$o/Notices.kt" "$f"/P30.{06,07,09}/ui/phone/src/main "$f"/P30.{10,11}/ui/phone/src "$a"/{src,away/src})
sha256sum "$a/AWAY.md" "$places" "$m"/{TitleManifest,FrozenCollections}.kt "$n"
find "${core[@]}" "${phone[@]}" -name '*.kt' -print0 | sort -z | xargs -0 sha256sum
"${kc[@]}" -classpath "$cp" -d "$o/core.jar" "${core[@]}"
cp="$o/core.jar:$cp"
"${kc[@]}" -classpath "$cp" -Xfriend-paths="$o/core.jar" -d "$o/phone.jar" "${phone[@]}"
run=("${jvm[@]}" -cp "$o/phone.jar:$cp" org.junit.runner.JUnitCore)
"${run[@]}" studio.ui.phone.AwayReturnTest
"${run[@]}" studio.ui.phone.{MidEpisodeReturnTest,AwaySceneTest,ReturnToPhoneTest}
```

Synthetic JVM only. This covers in-memory presenter recreation. Actual host and authenticated
director wiring, durable storage, P35.05 and P15.24 integration, Android, device and gate evidence
remain open. Preserve CAST-01, LOG_ROW, level-zero 2D fallback and the original independent and
owner holds.
