# Phase 01 build measurements

Measured on 23 December 2026 on the Linux builder with four CPUs, 16 GiB RAM and JDK 17. Each number is elapsed wall time including the wrapper. The daemon, dependency cache and local build cache were warm. Other jobs were active on the builder.

| Command | Preparation | Elapsed |
| --- | --- | ---: |
| `./gradlew gate` | Ran `./gradlew clean` first | 21,000 ms |
| `./gradlew gate` | Touched Module.kt in the engine | 4,903 ms |
| `./gradlew :app:assembleDebug` | Assembled debug once and touched StudioActivity.kt containing the composable | 3,508 ms |

Touching each file only changed its timestamp. Gradle reported “Configuration cache entry reused.” on the second gate. Keep this workload consistent when investigating a doubling in a later phase.
