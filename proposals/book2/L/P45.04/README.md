# P45.04 · Scripted store · isolated proposal

Run the P45.03 instructions first. From the same directory, use the coroutine jar already bundled
with the Kotlin distribution. No project dependencies are changed.

```sh
coroutines="$KC/lib/kotlinx-coroutines-core-jvm.jar"
"$KC/bin/kotlinc" -cp "build/l1/ownership.jar:$coroutines" $(find P45.04 -name '*.kt') -d build/l1/store.jar &&
java -cp "build/l1/store.jar:build/l1/ownership.jar:$coroutines:$KC/lib/kotlin-stdlib.jar" studio.services.core.FakeStoreTest
```

The fixture is single-writer and entirely in memory. Collect one flow per simulated Buy press.
Use one script outcome per attempt and set a failure before a call to exercise the error path.
A pending purchase stays outside owned results until the fixture settles it. A later host can
query the same fake after all collectors have gone away. No clock, account, payment or adapter is used.
P26.04 module wiring, the real response taxonomy, platform integration and all holds remain open.
