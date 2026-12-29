# P27.04 · How people speak

Synthetic JVM proposal against 5318a2b. Run from the branch root with LIB pointing to
the nine pinned jars. The example assumes they are already in lib.

```bash
LIB="$PWD/lib" bash proposals/book2/D/P27.04/verify.sh
```

The proposed speech duration counts whitespace-separated tokens containing at least one
letter or digit. A period after a token's last letter or digit adds one pause, even with a
closing quote or repeated dots. The word contribution rounds to the nearest millisecond
once per line. The stop pause is nonnegative with no specified upper bound beyond Int.
These punctuation and rounding rules are provisional. The answer pause is separate.

The four tests compile only this folder's model and pacing fixture. The fixture exercises
the proposed title default and contact override. Range failures are constructor diagnostics.
Cast loading must translate them before play. Serialization, actual cast and pacing classes,
compiler offsets, real title text and production director integration remain unverified.

P27.02 lacks the base manifest and thread classifier here. P27.03 lacks a resolver and
path inputs. P27.02, P03.06 and P03.11 remain dependencies. P25.25, Book 1 owner GO,
P26.01 and subsequent chapter holds remain in force. No ledger or acceptance change.
