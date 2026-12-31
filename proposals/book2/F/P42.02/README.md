# P42.02 · Source inventory before key assignment

Two source records with the same stable ID collapse to one in a map.
If the walk also misses the first record, comparing maps silently accepts that loss.
Pass the original list of ID and display-record pairs and the independent walk to
`matchTextInventory` before normalizing text. Use only a Ready result to allocate keys.
Addresses are local to this build. The returned values are stable IDs, not text keys.

Run from this directory with Kotlin 2.5 and Java 17 or later.

```sh
kotlinc script/compiler/src/main/kotlin/studio/script/compiler/text/TextExtract.kt \
  script/compiler/src/test/kotlin/studio/script/compiler/TextKeysTest.kt \
  -Werror -jvm-target 17 -include-runtime -d /tmp/text-inventory.jar
java -cp /tmp/text-inventory.jar studio.script.compiler.TextKeysTest
```

The check covers reversed traversal, duplicate identities in both orders, missing,
extra and repeated leaves, raw spelling and changes to scope, speaker or kind.
This isolated draft excludes the source producer, title walker and key allocator.
