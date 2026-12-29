# Scene ranges

Use the same JVM environment as P30.02 and run `bash proposals/book2/F/P30.03/check.sh` from the root. The host harness uses the pinned AST and extracts the two option enums without the lexer.

Resolve anchors to original item indices before calling bind. Use null only for an explicit context-end. Supply the indexed place definitions, explicit choice thread routes and a callback returning the first narration beat or null for non-narrative events. Each result describes a span without editing source items. A null entry in its choice map means scene routing.

For example, a decoded block with phone `away`, attention `follow`, heading `first-beat` and end `context-end` stops before the next thread switch. Notices and ledger answers are treated conservatively as phone content.

TOML and anchor wiring, classification of other delivery events, lowered pack sequence verification and chapter checks remain open.
A static heading cannot come from a nested conditional branch. Such a run needs an explicit place or no heading until selection is route-aware.
