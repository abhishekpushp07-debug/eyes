# P27.02 · Recording names

Synthetic proposal against 5318a2b. Run from the branch root with the pinned jars available.

```bash
LIB="$PWD/lib" bash proposals/book2/D/P27.02/verify.sh
```

The new ThreadNames.classify overload uses TitleManifest.apps for labels and kinds.
Only a unique recorder label and a nonblank place qualify. The caller supplies the
separator if it differs from the reference model's default. A missing app can leave
a stale name in Vocab. The manifest overload warns for every unknown delimited prefix
including mixed case, since the absent label cannot be recovered. The legacy Vocab
overload keeps its original uppercase-only warnings and app classification.

The harness compiles the proposal unchanged against synthetic kernel and manifest
signatures and compile-only annotation fixtures. It exercises neither serializer
generation nor the title loader. Keep fixtures outside the module. Integration needs
a real manifest check, compiler host selection by app id, serialization round trip,
exhaustive enum callers and an update to ThreadsTest.sixThreadKindsUseTheTitlesWords
which compares the enum size to six vocabulary-only cases. The pinned manifest has
no separator field. The compiler must supply any nondefault value.

P27.01, P03.07 and P03.09 remain prerequisites. No formal gate or ledger change.
P25.25, Book 1 owner GO and approved immutable P26.01 remain on hold.
