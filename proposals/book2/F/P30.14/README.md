# Scene hotspot validation

Run `bash proposals/book2/F/P30.14/check.sh` from the checkout root with the P30.02 LIB and SERIAL classpath settings. This compiles P30.02 places, P30.03 scene runs and the extracted kernel-backed Target.Hotspot definition from the pinned model.

Pass the original AST item list and its absolute choice index, resolved place, optional scene backdrop override, one decoded hotspot per option in original order, region IDs from validated art declarations and available pixel assets. An override replaces the default picture. Missing pixels with valid declarations leave the option rows usable and set artOwed. Missing or repeated region definitions fail. A right, left, centre declaration bound in that order maps right to zero even before pixels arrive.

A partial or oversized target list fails with BIND_SCENE_TARGET_COUNT before a region can be mapped to the wrong row. A missing or non-choice source item fails with BIND_SCENE_TARGET_CONTEXT. The parser must still supply verified art metadata and a resolved scene override. P30.13 gestures, coverage reporting, title data and on-device fallback remain unverified.

Swap two three-option questions after binding the scene, or replace a
question with a freshly parsed copy. The old run now refuses either input
with BIND_SCENE_TARGET_CONTEXT. A new list containing the original nodes
in order is valid. The caller must still associate each target list with
the intended choice before calling bind.

For compiler overrides, pass InteractionBinding.item and Overrides.targets
from the same binding with the complete original episode. The overload
looks up each option by its own source reference in AST order. Two matching
prompts can map right to rows zero and two respectively. Reverse the
declaration order in declarationOrderCannotChangeTheSelectedOption to
reproduce the ordering check. A copied question, shared choice or option
key, or missing or multiple targets fails before a row is selected.

This is an isolated consumer of the binder's map shape. A caller that mixes
generations or changes values under valid keys still needs independent
producer verification. Scene registration, lowering, decoded pack order
and actual button dispatch remain open.

For ordinary hotspot questions use the CheckedChoice overload immediately
after ClockBinding.resolve in the current choice iteration, before writing
the byOption map. Pass the loop's original InteractionBinding as current.
Retain a previous resolution and copy the binding on the same AST to
reproduce the stale case. The prior result is rejected even with identical
keys. A fresh resolution in reverse declaration order uses the current
option indices. Missing, extra and shared keys fail before projection.

The check script also requires the pinned serialization JSON jar on SERIAL
and extracts the compiler data constructors. This draft does not install
the hook in Binder, authorize clock artifact rewrites, or authenticate
forged or mutated CheckedChoice contents. The caller must supply the
current binding independently and discard failed compilation results.

## Real compiler regression

From the checkout root, run `LIB=/path/to/jars bash proposals/book2/F/P30.14/real-check.sh`.
Use the checkout's JVM dependencies in one directory, including Kotlin 2.5.0
compiler and serialization plugin, serialization core and JSON, immutable
collections, TOML, coroutines, annotations, Kotlin test, JUnit 4 and Hamcrest.
The script compiles the main kernel, model and compiler Kotlin sources.
For a peer replay, BASE can point to that exact combined jar.

Reverse the three option declarations while keeping the original question.
The test uses BindingFile.read, Binder.apply, the resolved art regions and the
scene draft before Lowering and V1 round trip. Decoded hotspot order and
pack bytes must agree. A new mapping must change the selected regions.
Omit the first row or switch the drawn asset to see the scene check reject
the input before lowering. The test calls the draft explicitly. It does
not register a scene parser, patch Binder, or test mounted input.
