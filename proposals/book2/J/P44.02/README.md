# P44.02 · Identity port proposal

Run `JARS=/absolute/path/to/jars bash check.sh` from this directory. The standalone check uses
JDK 21, Kotlin compiler embeddable and stdlib 2.5.0, Kotlin reflect 1.6.10, annotations 13.0,
coroutines core JVM 1.11.0, JUnit 4.13.2 and Hamcrest Core 1.3. No download is required.

A reference identifies a profile by object identity. The platform adapter must supply the same
handle for the same profile in a session. It keeps the actual platform identifier private.
The fake simulates button presses and external platform changes on one serialized driver.
No adapter, persistence, UI, upload permission or Gradle integration is implied.

The fake rotates an in-memory session marker synchronously on a profile transition. This lets
P44.04 detect a departure and return even if observers see only the final state. A display name
change leaves the same session active. The identity port and opaque handle are unchanged.
