# Scene ranges

Use the same JVM environment as P30.02 and run `bash proposals/book2/F/P30.03/check.sh` from the root. The host harness uses the pinned AST and extracts the two option enums without the lexer.

Resolve anchors to original item indices before calling bind. Use null only for an explicit context-end. Supply the indexed place definitions, explicit choice thread routes and a callback returning the first narration beat or null for non-narrative events. Each result describes a span without editing source items. A null entry in its choice map means scene routing.

For example, a decoded block with phone `away`, attention `follow`, heading `first-beat` and end `context-end` stops before the next thread switch. Notices and ledger answers are treated conservatively as phone content.

TOML table registration and compiler entry wiring, classification of other delivery events, lowered pack sequence verification and chapter checks remain open.
A static heading cannot come from a nested conditional branch. Such a run needs an explicit place or no heading until selection is route-aware.

Supply the absolute AST indices of resolved choices with a tool in toolChoices.
For a span 0..2 with a tool at 2, away fails at that question with BIND_SCENE_AWAY_TOOL
even with an explicit thread route. Ending at 1 or using in-hand keeps the route legal.
Omit the set only for episodes without tools. Resolution from the binding file is still pending.

Decode one validated string table with SceneBinding.decode(anchors.items, fields,
block.ref, anchors::at). Keep every key, including invalid or null entries.
For example, use from = 'event("Entry")', to = 'message(box, 08:00, "No")',
place = "room", phone = "in-hand", attention = "free" and heading = "place".
Pass all successful results to bind together. Discard the batch on any failure.
The isolated harness runs the pinned Anchors.at with a minimal season container,
extracted Context and a placeholder for the unused choice-block overload.

When binding scenes, every supplied tool index must point to a choice in the
same item list. Insert an event before a tool at index 3 and keep the old
index. Binding now returns BIND_SCENE_TOOL_INDEX at the event. Supply 4
instead to get BIND_SCENE_AWAY_TOOL in away mode or a valid in-hand route.
A missing index or one pointing to a different choice still requires the
caller to check identity against the current episode.

A run remembers each choice node at its absolute index. Bind two equal
questions at 1 and 2, then substitute the second at 1. The run still owns
the original first node only at 1. Rebind after parsing a new episode.

To reproduce stale option routing, reverse the two options of the same choice
during first-beat resolution. The original index and choice object still match,
but the old targets now point to different rows. Run.owns checks the ordered
option references captured before heading resolution. Restoring the original
references in order is valid. This does not authenticate a separate tool table.

For two adjacent scenes, replace the second question with an equal copy and
clear its tool and thread mappings while computing the first heading. Binding
uses the original batch in either declaration order. The second run rejects
the replacement node, keeps its original thread in hand and refuses the tool
when away. The caller must still supply the correct indices at entry.

Insert an event before a question at index 1 while retaining its explicit
thread route at 1. With scenes present, binding fails before any heading
callback with BIND_SCENE_THREAD_INDEX instead of silently routing question 2
to the scene. Updating the route to 2 preserves the thread. A stale index
that still names another choice requires caller-side identity validation.

Index a yard definition under the hall ID with an east spot in both places.
Binding the hall with a place heading must return BIND_PLACE_UNKNOWN before
using the yard name or spot. The matching hall definition still yields Hall.

During start resolution, change the end from the message to the preceding
choice and switch away to in-hand. Decode keeps the validated fields and
binding still rejects the message. Inserting an item during resolution
invalidates the returned indices and must fail with BIND_SCENE_ANCHOR.
The caller must keep the original episode unchanged after decode.

For decoded scenes, bind checks both explicit endpoint identities before
asking for any heading. Insert a choice immediately before the end message
after decode. Even with an updated thread route, the old range now fails
with BIND_SCENE_ANCHOR. Decode again to include the message. Away rejects
it and in-hand retains the route. A context-end still scans for the next
switch from the original start.

For an explicit end, replace a question between the anchors with an equal
copy or reverse its options before binding. Both edits invalidate the old
range with BIND_SCENE_ANCHOR before any heading lookup. Decode the current
episode and rebuild its routes and tools together. This check cannot prove
that the caller supplied a complete or correct mapping. Context-end ranges
still use live content, and manual indices have no decoded identity proof.

For explicit spans, reverse the same mutable option list in an anchor
resolver or replace an earlier option with an equal copy while looking up
a later heading. Both operations now fail with BIND_SCENE_ANCHOR. Keep
callbacks pure. Rejection cannot undo their external effects. Keep each
option's pins and tokens stable as well as its identity and position.
For example, change a PIN from left to right in place during first-beat
lookup. Binding rejects the batch with BIND_SCENE_ANCHOR. Changing a token
after binding also makes Run.owns return false. Checks compare values at
the boundaries and cannot detect changes already undone.

For a decoded context-end, replace the choice before the next thread switch
and supply current routes before binding. The new choice is valid. Reverse
its options during first-beat lookup and the batch fails with BIND_SCENE_ANCHOR,
even if the lookup belongs to another scene. Manual ranges still require
the caller to check ownership. This does not validate the route producer.

Reversing the tokens FOUND and SEEN in an existing option leaves its derived
flags in the original order. Decoding that row in an explicit span now fails
with BIND_SCENE_ANCHOR. A live context-end checks the current rows before
its heading lookup. Rebuild edited options from current tokens before binding.
The AST determines which tokens yield flags. Order and duplicates matter.
This checks row consistency only. The caller still owns route regeneration.

For a decoded batch, replacing a narration event with a phone message
during first-beat lookup used to leave an accepted away span over that
message. Removing the thread switch could also invalidate a context end.
Both now fail with BIND_SCENE_ANCHOR. Keep the entire episode's item
sequence stable during binding because the returned indices are absolute.
Manual ranges retain their snapshot behavior.

Decode a scene, then append its exact end node a second time after a thread
switch. Even though the original index still matches, the endpoint is no
longer unique. Binding fails with BIND_SCENE_ANCHOR before heading lookup.
This also applies to the start of a context-end range. An equal but distinct
node does not alias the anchor. Re-resolving textual anchors is the caller's
responsibility.

For an explicit range, decode an away scene with a message between two
events. Replace just the message with narration. Binding the old range
now returns BIND_SCENE_ANCHOR before heading lookup. Decode again to bind
the revised scene. Reordering interior events also invalidates the range,
since that could change the first narration beat. This compares item
references and the existing option snapshots. It does not verify a lowered
pack or change the live context-end rule.

Give a message anchor a nonempty text prefix, even with a clock. With only
one message in box at 08:00, message(box, 08:00, "") previously selected it
regardless of the text. Scene decoding now rejects that endpoint with
BIND_SCENE_ANCHOR. A unique one-character prefix still works without a clock.

Use a distinct AST node for each tool occurrence. If two scenes share the
same Choice object and only the second index is marked as a tool, the
first scene cannot safely treat it as phone-free. An away span containing
that object fails with BIND_SCENE_AWAY_TOOL at the question. Equal but
separately allocated choices keep independent routes. This guard cannot
detect a wrong offset pointing at a different choice or a missing tool
declaration. The binding producer must still verify occurrence indices.

## Verify tool positions against the decoded episode

Run `LIB=/path/to/jars bash proposals/book2/F/P30.03/real-check.sh` from the repository
root using the compiler, serialization plugin and JVM test jars used for P30.14.
The optional absolute BASE path must point to a compiler jar built from the same sources.

The isolated real/ check passes the bound episode to fresh lowering. It pairs each
Ask with the corresponding choice in traversal order, checks the operand and source,
then supplies absolute item indices to the existing range validator. Both tool
presentation and a named tool count. A second tool at item 3 with operand 1 must
block an away span covering 3 while a card at item 1 stays legal.

Use the decoded V1 pack for comparison. Canonical IR includes targets and direction.
Release, asset references and info pages are supplied after lowering and are outside
this check. An unchanged pack cannot prove the original source revision. The caller
must supply the current tree and its bindings. The test uses synthetic AST nodes,
actual choice binding, lowering and codec. No scene table registration or runtime
dispatch is installed. Whole-episode lowering here is for verification only.

### Verify a decoded tool decision

From the checkout root run
`LIB=/absolute/path/to/jars bash proposals/book2/F/P30.03/decision-check.sh`
with the real-check jars, Java 21 and sha256sum. The runner compiles VM and world
sources plus two pinned query excerpts. A change to either excerpt's source stops the run.

The synthetic fixture goes through the script parser, binding file, emitter and V1
decoder. It calls the scene draft explicitly. Moving the tool between two questions
changes which span can be away. Crossing the earlier pack with the later tree fails.
After an explicit card choice, the same hotspot Submit must try option 0 or 2 according
to the decoded binding. A miss also appends a journal entry but tries no option.
These checks use Vm.apply and Journal.append directly. They do not establish a current
tree issuer, registered scene syntax, actor dispatch, UI callback ownership or device behavior.

### Validate an episode batch against a pinned directory

Run decision-check.sh as above. In the temporary fixture, move the tool from
outside an away span to inside it by replacing the binding at the same path.
The old pack fails with BIND_SCENE_STALE_INPUT. The new pack fails with
BIND_SCENE_AWAY_TOOL. A repeated span in the same batch fails with
BIND_SCENE_OVERLAP. Changing a manifest comment before binding or adding
files.toml during a heading lookup invalidates the batch.

Supply bindSceneBatch with the approved sceneInventory and all scene rows
for one episode together. The draft reads and validates the manifest and cast
afresh, prepares the title once per batch and matches exact V1 episode bytes.
All anchors and tool offsets use the same episode. Keep heading lookups pure.
A later error discards the entire result and cannot undo callback effects.

This probe requires a stable directory. It compares TitleWalker paths and
SHA-256 values at entry and exit. Changes undone between reads can escape
detection, and identical bytes cannot establish a revision. An external issuer
must supply the complete rows, places and thread routes for that edition.
A stale row supplied at entry with fresh pins cannot be detected here.
The registered scene reader and title-wide compile hook remain open.

### Bind a selected edition

Use SceneEdition.bind for a complete, externally selected episode batch.
The issuer supplies the edition ID, full relative file inventory with SHA-256,
compile options, decoded V1 episode, ordered rows, place definitions and thread
routes together. The binder freezes those inputs and checks the requested
selection. For each covered Ask, its decoded direction must agree with the
thread at the original item index. Only a default or scene route stays local.

Run decision-check.sh on a POSIX filesystem with SecureDirectoryStream support.
The fixture simulates an issuer. Select A, then replace its binding with B while
A resolves a heading. A completes from its private copy. A second read rejects
B even when the live path later returns to A. Try an extra file, a missing
manifest, a link, an empty directory, a changed row and a contradictory route.
Each must fail. The optional Unit observer is a test hook for changing inputs during lookup. Its return value cannot set the title.
A system cue with no narrative beat fails BIND_SCENE_BEAT. The tool-move
control uses heading none and checks the scene choice independently.

The source tree must contain only the approved compiler inputs. Each opened
file is hashed on copy under no-follow directory handles. Only the private
read-only copy reaches manifest validation, the single prepare and anchor
resolution. This assumes a private temporary parent and trusted same-user
processes. The result describes the selected bytes, not the latest live tree.
A caller that invents its own approval can still authorize stale fields.
Real issuer authentication, registered scene extraction and delivery checks
remain outside this draft.

### Resolve headings from the verified episode

The verified path uses the first beat of the first Op.Narrate in the span,
matched by source reference from fresh lowering after the V1 byte check.
It refuses ambiguous event references. System cues and location changes
supply no heading. Try a cue followed by a narration with a quoted middle
dot and another beat. Only the first beat, including its quoted dot, appears.
The low-level SceneBinding.bind callback remains a caller responsibility.

Provide a compiler-only directory. Its entire file set must equal the
TitleWalker selection. Even a pinned .extra or unlisted.dat fails closed.
A broader delivery inventory needs its own approved projection before use.
Inside a scene, a compiled app(id) route has no representation in this
draft and is rejected. Outside the span, the original routing is untouched.

### Check the effect of a thread choice

Start with a silent option in a thread while the phone is away. Replace the
option with a quoted reply. The VM records a new thread bubble for that
reply in hand. The scene verifier now rejects the away version with
BIND_SCENE_AWAY_HAS_MESSAGE if any option at a covered thread Ask would
emit Op.Say. It follows the lowered Enter context and checks all outcome
operations. This does not suppress speech in a scene or alter the pack.
Actual host delivery and notification isolation still require separate checks.
