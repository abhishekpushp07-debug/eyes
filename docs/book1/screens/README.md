# Review the journey

The contact sheet is local review material. Keep its HTML and captured screens
out of public history. Use a private clone with the original inputs restored.

The renderer takes a story-ordered list of existing PNG captures, captions and
the golden census. At least sixty distinct light frames and six paired dark
frames are required. It rejects missing, duplicate and out-of-root images.
Each row in the census includes all goldens owned by that module.

The journey adapter and Gradle task await the upstream capture host. Once
registered, run the journey and its verification first, then run
`./gradlew contactSheet` and open `docs/book1/screens/index.html` offline.
Check the order, captions, theme pairs and census before sharing privately.
