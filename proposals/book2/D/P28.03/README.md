# P28.03 · Calls on one resolved episode path

Isolated compiler draft. Run `bash verify.sh` with LIB pointing at the existing nine jars. Four JVM methods use synthetic resolved contacts, positions and speech only. P27.04 supplies the actual proposed SpeechProfile. Source positions point back to the original lines and the plan never rewrites speech.

Give resolve one episode path at a time. Only call-relevant steps enter it. Scene is an explicit change of scene. A bare opening can end there or at episode exit. A connected context requires a matching end. The upstream grammar resolves contacts, plurals, durations and ordinal labels. A standalone end requires an ordinal. Written duration and note are retained independently of the natural spoken offsets. As in P27.06, only subsequent lines incur the next speaker's answer pause.

For a P28.09 answer, the compiler must seed the selected path with a temporary Open for the incoming contact. This belongs solely to planning and must never create an extra thread event or staged log row. The branch adapter and real event lowering remain open. A graph of answer continuations alone cannot prove that every connected context eventually closes.

P28.02, P27.03, P05.02 and P27.04 remain dependencies. Missing model and compiler integration, kernel diagnostics, title-specific episode counts, formal module checks and release gates remain unverified. No ledger change. Retain P25.25, Book 1 owner GO and approved immutable P26.01.
