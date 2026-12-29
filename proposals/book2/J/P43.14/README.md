# Streaming verification of one delivery unit

From this folder run `JARS=/absolute/path/to/jars bash check.sh` with JDK 21 and the existing Kotlin 2.5.0, coroutines 1.11.0, JUnit 4.13.2 and Hamcrest 1.3 jars. Keep P43.02 and P43.05 beside it. The runner compiles platform, services core and a synthetic consumer independently. The reference to platform is confined to that consumer test. No new product module edge is proposed.

Use the serialized IO owner and an immutable tree for the exact installation generation. Supply the trusted lowercase SHA-256 from the release catalogue. The verifier rejects links, missing or extra files, malformed or unsorted rows, size changes and digest mismatches. Each P43.03 payload streams once through SHA-256. The table must use LF endings and ASCII paths with rows of at most 4096 characters. The unit limit includes manifest.tsv. The compressed pack limit follows docs/assets.md.

The pure inspector consumes the complete pack stream, checks the envelope, episode, content hash and edition and returns the required engine API, or null on invalid bytes. It must leave the stream open. P06.12 PackCodec at ba04a43e and P10.03 SaveCodec at c63f1537 were inspected. This test substitutes a synthetic header. Actual PackReader, canonical JSON, supported engine range and title binding remain open.

Null from verifyUnit permits the corresponding P43.05 installation to publish its marker. A failed platform precheck can reject an incomplete unit earlier. Integrity requires the owning caller to discard that exact corrupt generation, confirm the rescan and wait for explicit retry. Store signals an IO problem. Preserve the receipt for reconciliation. The tests delete only their private corrupt generation. The verifier itself has no removal or progression authority.

The 12,000,000-byte test measures gross JVM checking-thread allocations after warmup, excluding fixture construction and native memory. This is a narrow allocation check. Whole-process peak memory, actual crashes and durability, Android scheduling, ownership reconciliation and real transport cleanup remain unverified.
