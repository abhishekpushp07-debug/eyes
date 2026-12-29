# P49.20 · A storyboard without a phone

From the checkpoint root run `bash K/P49.20/run.sh lib build-board`. In a checkout
use `proposals/book2/K` in place of `K`. Use a fresh output path, Bash, JDK 17+
with java.desktop, an ordinary local filesystem supporting symbolic links and atomic
rename, and the existing Kotlin 2.5.0 and JUnit 4.13.2 jars with their supporting jars.
Six isolated JVM checks use temporary neutral inputs and one-pixel images.

Pass the canonical checkout root, exactly its `build/storyboard.html` path and
a pinned list of script lines. Use a stable local build directory with a single
writer. Existing directory and page links are refused. The draft assumes no concurrent
directory replacement. Keep the page private, uncached and out of version control.

The replay callback owns route validation and playback. Use first-right for a null
route. Otherwise use the supplied local route file. Apply the requested language, shape
and theme. Yield shots in reveal order from OPEN to END using one-based line numbers
and stable keys per occurrence. Yield each scene at its first beat and each question
at its first visible surface. Draw the current frame on demand. Repeated keys of the
same kind and line are ignored, including immediate opening and ending redraws.
Each accepted frame is embedded as a PNG with its escaped source line. A failed
capture or incomplete replay leaves the previous page intact.

This is the task body only. The runner compiles it alongside its test. Real Gradle
task registration and module wiring, Book 1 screenshots, an actual default or file
route, visibility evidence, mini coverage and release exclusion remain open. Keep
P49.05, P01.13, P25.13, P25.25, owner GO, approved immutable P26.01, P42.25 GO,
F0 enrollment, H3 recovery, CAST-01, level 0 and 2D. No formal acceptance.
