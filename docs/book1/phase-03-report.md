# Phase 03 · Titles as data

Kotlin files changed to add a title: 0

The compiler loaded four manifests and casts on engine API 1. Each returned zero warnings and zero errors.
The temporary fourth title differs from the template only in its id and name.

| Title | Contacts | Threads | Apps | Episodes | Errors | Warnings |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| tareekh | 27 | 26 | 7 | 6 | 0 | 0 |
| mini | 3 | 6 | 7 | 2 | 0 | 0 |
| starter | 2 | 2 | 6 | 1 | 0 | 0 |
| demo-scratch | 2 | 2 | 6 | 1 | 0 | 0 |

## Verification

- All six original UTF-8 scripts matched their supplied SHA-256 values. The independent byte check found no problems. The cast resolves 26 speaker tokens and 26 thread names. One contact does not speak.
- Tareekh uses 24 distinct emoji in 101 occurrences. Two need font review above Emoji 12, 🥹 U+1F979 and 🫡 U+1FAE1, once each. Mini uses two distinct emoji once each, with only 🫡 flagged. These are rendering recommendations, separate from manifest validation.
- The genericity guard checked 83 forbidden words. A scratch reference to a title-specific name failed the build, then removal passed.
- Kover line coverage measured 97.55% in the model and 97.256% in the compiler. The canonical model test ran 200 samples for each of 23 serializable types, or 4,600 round-trips. The loaded title and cast matched their UTF-8 golden exactly.
- New synthetic stories use the same grammar with a .story suffix to keep protected .txt files unchanged. The supplied reference parser accepted both mini episodes and the starter with zero unparsed lines. The standalone .txt exports produced the same results. No writer-owned brush-off dialogue was added.

## Reproduce the extra title

Start from a working tree without a demo-scratch folder. Use an isolated checkout.
Run these commands from the repository root. The final move removes the scratch title from the checkout.

```sh
test ! -e titles/demo-scratch || exit 1
cp -R titles/_template titles/demo-scratch
sed -i 's/^id = "starter"/id = "demo-scratch"/; s/^name = "The Last Lift"/name = "Demo Scratch"/' titles/demo-scratch/title.toml
./gradlew :script:compiler:test --tests '*.TitleInventoryTest'
cat build/reports/titles/inventory.tsv
git diff --name-only -- '*.kt' '*.kts'
mv titles/demo-scratch "$(mktemp -d)/"
```

The measured run also compared checksums of all tracked and new Kotlin and Kotlin build files before and after copying the title. They matched. The scratch directory was moved outside the checkout.
