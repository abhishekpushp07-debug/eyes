# Asset-only bundle projection · isolated JVM draft

Run `JARS=/absolute/path/to/jars bash check.sh` with JDK 21, Kotlin 2.5.0 and existing JUnit 4.13.2 and Hamcrest 1.3. The checker intentionally accepts a small ZIP projection of delivery assets and module manifests. It rejects all other entries, including DEX and BundleConfig.pb. Do not run it as a release bundle check.

Supply trusted compiler cuts and SHA-256 for every uncompressed payload including each unit manifest. The provisional layout is `base/assets/<unit>/<relative path>` for base units and `<unit>/assets/<unit>/<relative path>` for on-demand units. Require `<module>/manifest/AndroidManifest.xml` for each. Tests substitute strings for binary manifests, a path predicate for the existing Book 1 scan and a supplied arm64 estimate for download measurement. The misplaced-file control moves the second payload to base and checks the exact failing name.

P43.01 proposes at most 100 asset packs, distinct from P43.03's 100-unit build limit. The test checks each unit's 60,000,000-byte uncompressed cap separately. The supplied base download ceiling follows the 18 MB script-only row in budgets-addendum.md. No final-media allowance is assumed. This check never imposes a daily queue limit.

P43.04 generated layout and complete bundle, P25.09 measurement, P25.10 scanning and their approvals remain open. Reconcile actual delivery metadata, inventory, owner-approved final-media line, real two-title build, Gradle task registration and scratch mutation before any release claim. No shared budget document has been modified.
