# P41.05 · Scaled text

From this directory with Kotlin 2.x and a JDK with fonts installed, run

```sh
kotlinc *.kt -include-runtime -d /tmp/scaled.jar
for test in ScaledTypeTestKt ScaledTypeShotsTestKt; do
  java -Djava.awt.headless=true -cp /tmp/scaled.jar studio.ui.kit.$test
done
```

Use fontScale with the reported system scale (default 1) and saved player multiplier.
Supply a wrapping measurement function as shown in jvmType. Each UI thread owns a ScaledType cache. Width means usable content width after padding.
The fixtures assume one pixel per dp, 16 sp text and 96 dp of pill content.
The status pair supplies a fixed face and a scalable shade label. Nine in-memory
Java2D renders exercise wrapping and bounds. Device typography, platform caches,
real screens, production pill sizes and Android screenshot comparisons remain open.
