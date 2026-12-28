# Typed document binding

Keep P31.02 alongside this directory. Run `bash check.sh /path/to/compiler-libs /path/to/kotlinx-serialization-core-jvm-1.10.0.jar`
with the JDK and compiler classpath listed in P31.02. This draft consumes parsed blocks with sentence boundaries
already established. The parser supplies template capabilities and maps metadata to the DocMeta property names.
It preserves auto numbering for the layout and snapshots lists before the builder can reuse them.

The file parser, source diagnostics, scan and capture binding, and production compiler wiring remain open.
