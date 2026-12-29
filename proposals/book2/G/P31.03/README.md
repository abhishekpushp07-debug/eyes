# Typed document binding

Keep P31.02 alongside this directory. Run `bash check.sh /path/to/compiler-libs /path/to/kotlinx-serialization-core-jvm-1.10.0.jar`
with the JDK and compiler classpath listed in P31.02. This draft consumes parsed blocks with sentence boundaries
already established. The parser supplies template capabilities and maps metadata to the DocMeta property names.
It preserves auto numbering for the layout and snapshots lists before the builder can reuse them.

The file parser, source diagnostics, scan and capture binding, and production compiler wiring remain open.

## Reading positioned document tables

Run `bash binding.sh LIB CORE BASE` here. BASE is the checkout at
`5318a2bce38e7d2a08aaed51390d89613e977155`. For sparse references the optional fourth
argument supplies the same checkout's compiler sources separately. The test patches a temporary
BindingFile.kt and runs its reader with synthetic positioned tables. The JSON and TomlSource
stand-ins under fixture belong only to this test. Keep binding/src beside DocBindingV2.kt in
the compiler. For a doc block with a non-null paper, call `paper.bind(templates)` and propagate
the result before lowering. Legacy pages stay on the original validation path.

The draft uses a one-based page on the first block of a new page, then inherits it.
Heading, para, signature, stamp and annotation take words as an array of sentences.
Use label and value for a field, cells for a row, and no words for a rule.
A separate annotation table follows the block it annotates. Distinct source lines determine
the order across the two arrays. Missing or ambiguous positions are rejected.

```toml
[[doc]]
id = "sample"
template = "base"
stub = 1
[doc.meta]
author = ""
[[doc.block]]
kind = "para"
number = "auto"
words = ["North", "South"]
[[doc.annotation]]
hand = "hand_b"
ink = "blue"
words = ["East"]
[[doc.block]]
page = 2
kind = "signature"
words = ["A"]
```

Real Tomlj positions, scan and capture, pin resolution, the production Binder and pack output
remain unverified. A successful structural read alone cannot authorize a document.

The bridge reports BIND_INVALID with the document diagnostic in the message until dedicated codes exist.
