# P49.10 · Rehearsal strip

From the checkpoint root run `bash K/P49.10/run.sh lib build-strip`. Use
`proposals/book2/K/P49.10/run.sh` from the checkout. Supply JDK 17+, Bash 4+, existing
Kotlin 2.5.0 and JUnit 4.13.2 jars, the adjacent K drafts and a fresh output path.

Keep this surface in ui/hub/src/debug and tests in testDebug. The strip presents a
panel only when pulled open outside golden capture. Omit both drawing and hit area on
null. Refresh the panel on each reveal, reload, change of selection, close or capture.
Dispose it with the scene. Calls and callbacks run serially without reentry.
Render the strip's displayed property. A thrown refresh leaves the last successful
panel visible with controls retired. Closing the strip, starting golden capture or
getting a null panel clears it. On a thrown frame or map read, selection is
observed once before the exception escapes.
A lost selection reply does not establish a generation change. Do not retry it in
the same call. During a tap, a lost or changed selection also retires that panel.
Check selection once after hurry or a request, even on a decline or throw. A changed
selection leaves the old panel visible but inert. Preserve a returned command result
when that check succeeds. A command can take effect before either reply is lost.
On a throw, leave the panel inert and propagate the failure. If both calls throw,
keep the command failure primary unless it is an IOException and the selection
failure is not. Suppress the other failure unless identical. Do not replay the command.
Refresh from the live session and require a new gesture on a fresh panel.

Pass the same live occurrence object selected before any reads. Retire it permanently
on replacement, edit or loss, even on equal bytes. Construct Frame with this occurrence
as its first argument when accepting the redraw. Never relabel a retained frame with
the selection at display time. Until the matching frame arrives a replacement gets
no panel, map read or controls. Supply a projection of the accepted
P49.08 redraw with version, content hash, time of last successful reload in epoch ms
(null before the first), revealed row count and zero-based instruction per ordered row.
Keep nulls for unmapped rows. Lookup must use the checked P49.09 map of that same pack,
episode and generation. For a retained map use `DevSourceMap.read(bytes) { selectedRevision() }`
with the same immutable selection lifetime. A fresh frame with an old map may be
displayed with an unknown line until its own map arrives. Never infer a line from row order.

Bind hurryWait to the director's skippable wait only. The host validates jump bounds,
tier, language and window options. Apply normal accessibility, cost and tier caps.
Forward approved commands to the rehearsal host, including the P49.11 inspector switch.
No save, dispatch or recovery authority follows from this panel or a local marker.
Preserve F0 enrollment before reads and H3 independent recovery decisions.

The runner compiles hub separately with explicit API and standard library only, then
tests it alongside synthetic P49.08/.09 inputs. The extra class check builds a tiny host
with this draft's main plus release or debug sources. Only debug contains the strip.
Real Android release and beta class scans, Compose gestures, golden exclusion, app
routing, VM hash and director integration remain open. The hash test uses a synthetic
journal with restart as a positive control. No formal acceptance.

Retain P49.08, P49.09, P13.13, P25.25, Book 1 GO, immutable approved P26.01, P26.25,
independent P35/P42 review, P42.25 GO, P50 owner GO, CAST-01, LOG_ROW, level 0 and
2D stills. The Book 2 skills reference was unavailable in the supplied pin.
