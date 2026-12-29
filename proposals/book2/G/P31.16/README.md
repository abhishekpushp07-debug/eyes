# P31.16 · Page recording cache

Keep P31.02, P31.05 and P31.07 beside this folder. Run `bash check.sh LIB CORE` under HotSpot JDK 21.
LIB contains Kotlin 2.5.0 compiler and runtime jars, JUnit 4.13.2 and Hamcrest 1.3. CORE points to
kotlinx-serialization-core-jvm 1.10.0. The replay allocation test needs ThreadMXBean allocation support.
The script compiles the model and files separately with strict explicit API and checks the source hashes.

Use one PageCache per bound document, theme and set of available image keys. Pass the tier limit in
bytes. DocumentPages accepts the same document instance as each ScanPage, with its immutable template
table and current scan bindings. Missing and unmapped images use the measured transcript. Rebuild on
image availability changes. The viewer owns the development tag, live line actions and word writer.

- Keep the key returned by prepare and replace it after eviction. Each width and scale bucket shares
  one whole-document measurement across resident typed pages. Charge retainedBytes for that whole table
  once, or for a scan's single geometry sheet. Each picture declares its separate retained cost.
- Record typed slots at their original positions and clip to the requested page-space rectangle.
  Scans receive an outward-rounded source crop in pixels and a target decode size capped by that crop.
  Use the image pipeline's sized region decoder. Return null on failure. Replay must compensate for
  the crop and recording scale without allocating.
- Pass each viewport change before drawing. Record detail on the worker and deliver it to the serial
  viewer executor. Close on exit and drain queued completions. Rejected delivery releases on the worker.
- Compute outline on selection changes outside draw. Draw that overlay after replay under the same
  transform. For a word selection pass the current picker's normalized region. Clear it with the picker.
  A typed fallback uses its whole selected line box.

Synthetic JVM draft. TemplateEngine and ScanPage are real proposal sources. Metrics, image dimensions,
recording, playback and byte costs are synthetic. The allocation counter covers warmed cache replay.
The budget covers resident layouts and pictures. Queued work, transient decoder memory, tier integration,
Android recording and clipping, sized image pipeline calls, gesture timing and device evidence remain open.
Keep P31.05, P31.07, P17.05, P19.21 and original JVM checks. P25.25, owner GO and approved immutable
P26.01 book2-start remain prerequisites for integration.
