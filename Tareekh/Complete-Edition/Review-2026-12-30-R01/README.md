# Tareekh · Season 1 · Source review R01

30 December 2026 · Work in progress · No chapter approved for release

This is a reproducibility note for the filtered recovery package. It contains no player build. Keep all earlier checkpoints intact.

## Recovery

Use the [recovery guide](../Recovery-2026-12-30/RESTORE-GUIDE.md) and the [source manifest](../Recovery-2026-12-30/PUBLIC-SOURCE-MANIFEST.json) at revision `082f7f82dbe6e939fafed489a4955e9a2ccb0b94`. Check each part against its recorded SHA-256. Join split parts by ascending offset. Verify the assembled archive against the table before opening it. Keep the source archive separate from every new build.

The 15 reconstructed ZIPs matched their declared byte counts and SHA-256 values. Their parts matched the Git blob IDs in the pinned tree. The filtered index has 25,063 records and 14,245 stored objects. The source manifest records 8,017 exclusions. The index represents 502 of 503 input archives. The C07 subset has records from 31 of 32. Do not infer completeness from a successful checksum.

| Chapter | Bytes | Records | Objects | ZIP SHA-256 |
|---|---:|---:|---:|---|
| C01 | 3134919 | 1312 | 778 | `ee56afba559c88922089c720f966829395d857bc2f4a21c68617501259ecc5da` |
| C02 | 3352053 | 1231 | 819 | `425a79dfc62802994208845e374dd328f1027b9d319f66a3199e7cfdb5a679d8` |
| C03 | 3844442 | 2179 | 997 | `82e95014e819a46edb62c40680f1814ff81e6a9f05fce22d42065984f44e0677` |
| C04 | 4361883 | 1336 | 796 | `06f5d5981d67b3cc33d992e725f7909eeb766959ba713c1e662ec9b008be4686` |
| C05 | 4633823 | 1307 | 894 | `99db5697e04bbd3ecd38f3cdb281bcd9b10e86c1ed2516f3094c89f232a046f1` |
| C06 | 8673304 | 1729 | 1196 | `36437d15a21385a27db226052b3ed1eb8e128327465056caaa546a2d4887b42d` |
| C07 | 4785651 | 1234 | 887 | `8494b4f2fd2689c4e18950e4ad8174a4a26163a6f165abb1159cfd58037e2ecb` |
| C08 | 4598820 | 1124 | 858 | `1969646d4a35ab4a5064ae87da4f439c873b746debdad0b04915b9e1833e2d07` |
| C09 | 4857675 | 2086 | 903 | `c13b23f999c465c215c099d1c8bab51625ca92552ef916483ca995b0b0636e7a` |
| C10 | 3259915 | 1166 | 653 | `ae3eba92e0ab5416385fa56cfc451b553130b0fbee90c58d7ca769f4c52372fa` |
| C11 | 6749029 | 3832 | 1270 | `ef0f3019fc9fd1db59624a480da07a5806b5f4436cf0e62ad2f2ab0437df4184` |
| C12 | 8507268 | 1372 | 1088 | `e067864c4206e17a5523ad29a94f391f7dd37381511b1a0091ade46f2d7e1485` |
| C13 | 3062016 | 1274 | 792 | `730ef206da02d59097485d8d216138c78678fc76d768599ccdda0a004d5c7300` |
| C14 | 4389397 | 1629 | 874 | `375b7560521f545a12540defcb501b61641ab6fed585b7d5a0a378c8626d0120` |
| C15 | 5937474 | 2252 | 1440 | `41051e84e4786d2f1d9fc29465165188522a3c17c5457bf38a0e323a54c93b79` |

## Review boundaries

The comparison baseline for the alternate web edition is `094691ef11c3c8dc4286de8fd6e0b7a3e3f72184`. The local model replay reproduced the 24 reference runs. Additional legal paths reached all 729 indexed model scenes across the combined sample. This measures scene reachability. Branch combinations, human comprehension and Android behavior require separate tests.

The revised opening passed 179 applicable desktop WebKit checks across two languages through the start of Part 2. Two layout assertions were inapplicable. All 17 reload comparisons matched. A separate missing-video test passed 13 checks and one reload comparison. Results apply only to the private opening candidate. Device testing remains open.

## Production plan

| Phases | Work | Orders |
|---|---|---:|
| 01–04 | Recovery, chronology, shared runtime and evidence permissions | 100 |
| 05–19 | One chapter per phase with independent acceptance | 375 |
| 20–23 | Gameplay, media, save compatibility and accessibility | 100 |
| 24–25 | New-reader observations and sequential release decisions | 50 |

The 625 internal work orders are separate from the Eyes roadmap. No roadmap pocket closes here. Before promotion, require a fresh native build, independent host tests, real device checks, rights approval, unassisted reader observations and signed continuity decisions in order.
