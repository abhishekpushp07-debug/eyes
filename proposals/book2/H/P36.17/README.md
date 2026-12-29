# Image requests bounded by slot and budget

P36.17 is an isolated JVM proposal. Supply physical pixel bounds and viewport distances. Zero marks a
visible picture. The viewer requests one source region above 2× zoom. Call `duringTyping` for the next
picture on the decode worker.

## Reusable views

Create a `Binding` per view with the decode executor, a serial host executor and a synchronous display
callback. On that host publish the viewport, then call `bind` for each visible slot or `bindViewer`
for its screen or tile. Rebind on pan or zoom. Each pending delivery pins just its exact request.
Replacing the viewport cancels old deliveries, even if the picture has reappeared. A fresh binding
can join the same running decode. Displayed images stay pinned until `clear` or rebind.

The display callback must drop the previous reference before returning from `show(null)`. Calls to
clear or bind during detachment are ignored. Keep callbacks nonthrowing. Clear on recycle and before
host shutdown. A picture held by multiple views stays charged once until the last view releases it.
The raw slot and viewer functions are for short-lived reads. They conservatively pin all variants read
directly while the picture remains visible. Use bindings for panning under tight limits. A failed
decode or rejected dispatch leaves the placeholder until the next bind.

## Budget and checks

One owner admits reservations against both tier and aggregate limits. Call `tryOtherBytes` with the
total for all other pools before growing them and after shrinking them. Exclude images from that total.
Reserve every extra chunk before allocation and release partial work on failure. Supply a reader for
the backing allocation and discard rejected results. A late overrun can be refused for retention, but
its transient peak has already occurred.

Twenty tests use synthetic 2048-pixel sources, JVM array lengths and controlled queues. They include
a twelve-picture scroll, the 122,880-byte exact fit and excesses of 1, 2,304 and 6,400 bytes. The host
tests reject a 321-byte backing on a 320-byte reservation and refund 32 bytes for a 288-byte backing.
They also share a tile while a second visible image stays pinned, reject a pan at capacity, then resume
after the last old tile release. A rejected host delivery frees its pin for other pools.
Android bitmap allocationByteCount, hardware residency, real view scheduling and integration with the
other pools remain unverified.

## Reproduce the isolated JVM check

Run in Bash from the proposal root with JDK 21. Set LIB to an absolute directory containing the
Kotlin 2.5.0 embeddable compiler and its runtime, kotlin-stdlib-2.5.0.jar, junit-4.13.2.jar and
hamcrest-core-1.3.jar. The sources target JVM 17.

```bash
set -eu
src=proposals/book2/H/P36.17/src
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect \
  -jvm-target 17 -classpath "$cp" -d "$out" "$src"
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.media.SizedDecodeTest
```
