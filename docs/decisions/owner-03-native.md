# Owner decision 3 · Required release libraries

Accepted 24 December 2026 for P01.24.

Require exactly one copy of `libandroidx.graphics.path.so` for each of
`arm64-v8a` and `armeabi-v7a`. The release check rejects missing, duplicate,
renamed and additional copies, including those for another ABI. The
[ELF and alignment checks](ADR-0005-path.md) still apply to both files.
This replaces the original expectation of zero native libraries.
