# Screens

Compose screens on a computer without dl.google.com: compiled against Compose for desktop 1.7.3, the newest one whose parts all lie on Maven
Central, and drawn into pictures one can look at. The kit's own files are used as they are; two of them ask Android for something and have a
stand-in in `src/main/kotlin/stand` (the look of a press, and the check for a missing description).

`bash tools/book3/lane.sh :screens:test` checks sizes, spoken words and time in a real composition and draws every screen into
`build/lane/look/*.png`. `picture(Phone(dark, font, width, height)) { YourScreen() }` is one screen, `sheet(name, pictures)` puts many on one page.

To see your own screens: add their folder and their files to `srcDir` and `include` of `:screens` in `lane/build.gradle.kts`, and a file next to
`KitLook.kt`. A screen that needs a kit file which is not included yet: add it; what asks Android directly needs a stand-in.

These pictures are for looking. They are no goldens: fonts and rounding differ from Android's, and a check of kind SHOT stays `pending-build`
until the phone's own renderer has drawn it. Compose here is older than the one in the app, so a brand-new function may be missing.
