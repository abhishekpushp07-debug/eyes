# 3D release size

The arm64 download grew by **3,181,883 bytes** in the paired release trial.
Both download limits passed.

| arm64 budget | Measured bytes | Limit in bytes | Remaining bytes |
| --- | ---: | ---: | ---: |
| 3D increase | 3,181,883 | 6,500,000 | 3,318,117 |
| Base app | 5,161,409 | 15,000,000 | 9,838,591 |

## Download estimates

Both local release builds started at `aa732b2743a01cbecf645dc778e418334f59c718` (Phase 23).
The second included the Phase 24 changes and the 3D objects setting.
Both used the same trial application ID and test resources with temporary signing keys.
Bundletool measured the base without title packs on API 35 at 420 dpi with locale en-US.

| ABI | Before (bytes) | After (bytes) | Change (bytes) |
| --- | ---: | ---: | ---: |
| arm64-v8a | 1,979,526 | 5,161,409 | 3,181,883 |
| armeabi-v7a | 1,979,274 | 4,856,950 | 2,877,676 |

## Packaged native libraries

The table shows compressed Android App Bundle entries. Bundletool estimates the
download separately, including split packaging and transport compression.

| Library | arm64-v8a (bytes) | armeabi-v7a (bytes) |
| --- | ---: | ---: |
| `libandroidx.graphics.path.so` | 4,242 | 3,986 |
| `libfilament-jni.so` | 1,207,220 | 1,096,933 |
| `libfilament-utils-jni.so` | 244,244 | 210,551 |
| `libgltfio-jni.so` | 1,662,315 | 1,502,410 |
| Filament only | 3,113,779 | 2,809,894 |
| All libraries | 3,118,021 | 2,813,880 |

The Phase 23 bundle carried only the AndroidX path iterator for each ARM architecture.
The Phase 24 bundle contained the same path libraries and six Filament libraries.
All eight passed the 16 KB alignment check. An independent `readelf -hlSW` check
confirmed their ARM architectures, load alignment of at least 16,384 bytes and
the absence of debug sections and `.symtab`.

## Shared lighting assets

| Entry under `base/assets/rigs` | Compressed bytes |
| --- | ---: |
| `README.md` | 489 |
| `desk.ktx` | 19,311 |
| `night.ktx` | 15,723 |
| `office.ktx` | 17,396 |
| All lighting entries | 52,919 |

The three KTX files total 388,108 bytes before compression. Neither bundle
contained the benchmark model.

The paired build predates a four-byte wording change to the rig credits. The
489-byte compressed README and the 52,919-byte lighting total describe the
measured bundle. The three light maps and the compiled ground material are
unchanged. The latter occupies 10,914 compressed bytes outside the rig directory
and is included in both ABI download estimates for the second build.

## Reproduce

With the same local release inputs, run `./gradlew :app:sizeReport` at `aa732b27`
and save the release bundle. On the Phase 24 revision run the following command.

```sh
./gradlew :app:sizeReport :app:nativeReport \
  -Pstudio.baselineBundle=/path/to/phase23.aab
```

To compare two existing bundles with `:app:nativeReport`, also pass
`-Pstudio.nativeBundle=/path/to/phase24.aab`. Read the download estimates in
`build/reports/size.md` and the paired measurements in `build/reports/native.txt`.
