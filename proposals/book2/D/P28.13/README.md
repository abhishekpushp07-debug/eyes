# P28.13 · Recents and people

Partial JVM proposal adapted from the earlier log projection. The P28.04 selector supplies revealed rows. The title supplies its app label, icon, contact names, story days and localized descriptions. A missing declaration hides the app. Missing contact labels hold the projection. The duration-only glyph leaves direction unspecified because the selector carries no direction for that kind.

Sort by descending story day and time, breaking ties by reverse reveal order. Collapse adjacent calls of the same contact and kind within a day. Keep every occurrence on the contact page. Per P28.17 the badge counts unseen groups. The separate unseen total counts individual missed calls, including plural events. Full log visibility acknowledges the displayed misses. A later addition to a seen group reopens it, even at an earlier story time.

One serial writer retains the authoritative selector, issued visit IDs and seen history outside both restored views. Only the writer may authorize a new visit. Withdraw on navigation, history or selection change. Reattaching the same visit replaces the old frame. A contact action retires the visit before requesting navigation, including if the receiver throws. Never reissue after an uncertain request or recreate authority from either copy. Missing authority holds.

The navigation request grants no engine action. The receiving host must independently authorize any performed control. P28.04, P28.06 and P16.12 remain prerequisites. No durable restart, actual navigator, story verification, Android rendering or SHOT evidence. Preserve P25.25, Book 1 GO and approved immutable P26.01 holds.

Run here with Bash, JDK 21 and LIB pointing at the existing Kotlin 2.5.0 and JUnit 4.13.2 jars. Engine and apps compile separately.

```bash
set -eu
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
cp=$(printf '%s:' "${LIB:?}"/*.jar)
compile=(java -XX:-UsePerfData -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -Xmx384m -cp "${cp%:}" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect)
"${compile[@]}" -cp "${cp%:}" -d "$out/engine" ../P28.0{4,5}/engine/src/main
"${compile[@]}" -cp "$out/engine:${cp%:}" -d "$out/calls" ../P28.06/apps/calls/src apps/calls/src
java -cp "$out/calls:$out/engine:${cp%:}" org.junit.runner.JUnitCore studio.apps.calls.{IncomingCallTest,CallLogScreenTest}
```
