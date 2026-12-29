# Story path · isolated JVM draft

Run `JARS=/absolute/jars SOURCES=/absolute/inputs bash check.sh` here with JDK 21, Kotlin 2.5.0, coroutines 1.11.0, JUnit 4.13.2 and Hamcrest 1.3 jars. Keep siblings J P43.02, .07, .09 and P44.02. Copy these private inputs together by basename.

- H34 handoff overlay/docs/architecture/modules.toml and overlay/build-logic/convention/src/main/kotlin/CheckModuleGraphTask.kt
- D22 dc6a02a0 proposals/book2/D/P39.02/services/core/src/main/kotlin/studio/services/core/access/{AccessPolicy,EpisodeAccess}.kt

Input SHA-256 values

```
8b7d5fa90e5376416df9343f7e73c188f695fa0b684f7151874a90b9b7f11710  modules.toml
dc73d9e1fe03bd289cca2610ba54a3a5775f31bc3d94205c1c321119f64e45a6  CheckModuleGraphTask.kt
e2ed9a29413cae4b9274eac29b8b4f57f76b31608072992d772cdacd2806872b  AccessPolicy.kt
ebf14ab1e15bcdc1a4a11137fa3c1bb0f653ef9312ebe16fb44328f2842ef206  EpisodeAccess.kt
```

The runner extracts H's unchanged pure policy and inventory functions into temporary test sources. It checks reachability in the actual 29-module policy and admission of representative inventory records. A scratch policy exercises hub access to core and rejection of indirect access by chat. Keep H's stricter app-only rule in force pending an approved hub change.

A single isolated harness compiles the recorder with platform and services interfaces. It checks verified P43.07 access before a synthetic three-input loop. Its independent expected digest covers bytes 0, 2, 5 and 10. Controls inject delivery, connectivity and identity calls and swallow their refusals. The recorder must still detect each.

Real Gradle registration, independent module inventory, resolved production variants, the actual mini title and engine hash, full port coverage including cloud saves and Android remain open. This tests the guard and recording window only.
