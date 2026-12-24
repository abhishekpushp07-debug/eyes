# Download size

The base app may use 15 MB on arm64. The 3D stack has a 6.5 MB allowance within that total. Each title’s media may average 8 MB per episode. One MB is 1,000,000 bytes. Enforcement starts in Phase 25.

Run `./gradlew sizeReport` with the release signing environment configured. The release bundle remains untouched. The report at `build/reports/size.md` gives bundletool’s maximum download in bytes at API 35, 420 dpi, English (US), with one supported ABI per device. The task measures a second copy of the bundle without the title asset directory to isolate the base. Measurements use local unsigned analysis splits. Store signing can change the delivered size slightly.

The category and file tables use compressed ZIP entry bytes in the selected APKs. They expose where the space went. Bundletool calculates downloads across complete APKs including their headers, alignment and transport compression, so the table sums can differ from its totals. A category for a title includes its pack as well as media. Use the media inventory when checking the per-episode allowance.

## Measured history

| Phase | arm64 base (bytes) | arm64 total (bytes) | v7a base (bytes) | v7a total (bytes) |
| --- | ---: | ---: | ---: | ---: |
| 13 | 1187519 | 1187519 | 1187253 | 1187253 |

The latest Phase 13 trial includes the fixes to the hub, recovery and press feedback. It used a disposable test identity and icon, without title packs. Base and total therefore match. The prior measurement remains in Git history. Production branding and signing are separate.
