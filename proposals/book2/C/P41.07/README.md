# P41.07 · Contrast on resolved reading surfaces

Run from this directory with a JDK and Kotlin 2.x.

```sh
kotlinc *.kt -include-runtime -d /tmp/contrast.jar
java -Djava.awt.headless=true -jar /tmp/contrast.jar
```

The inputs are final opaque sRGB samples after compositing. The headless JVM test renders synthetic swatches.
Only the test uses AWT. The checker and palette sources are pure Kotlin. For adoption, share those sources
with the compiler without depending on an Android module. Call tokenContrast after resolving each override
for each theme. Production token coverage, real glass composition and device rendering remain separate checks.

Pass the explicit On preference and the positive system contrast flag separately. In this policy a raised
system level still enforces the minimum when the saved preference is Off or System.
