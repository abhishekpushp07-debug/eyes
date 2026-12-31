# Language rules

Declare one source tag explicitly for keyed packs. Keep source words verbatim.
Resolve anchors on the source, preserve the field's identity across moves and
scope each key to its title and, where applicable, episode. Shared names have no
episode. Stop on duplicate keys before building a map. Carry translated answer
spans against the original target. Require fresh review if the source or target
language changes, even when the text is identical.

Match complete shipped tags ignoring ASCII case and retain canonical spelling.
Reject duplicate declarations after case folding. Preserve script subtags.
A planned translation is unavailable until complete and independently reviewed.
The following examples use a synthetic catalog with source `hi-Latn` and `en`.

| Input | Result |
| --- | --- |
| No choice and phone list [`hi`] | Suggest `hi-Latn` without saving it. |
| Saved story `en`, app changes to unavailable `hi` | Keep `en` silently across reopen. |
| Unavailable saved app tag and a still valid linked story choice `en` | Restore the link before considering a phone suggestion. |
| Development `en` misses K twice, then supplies L | Keep `en` selected. Report K once and give both K rows the source tag, even for identical text. |

Never use location for suggestions. A rejected request leaves the stored choice
untouched. Retirement of the story choice itself needs a separate migration decision.
Missing source text is an error. In development, include borrowed values with their
supplier tags in the selected table so a miss requires no second table decode.
Keep review, reporting and preferences outside simulation state. Negotiate reader
support before writing a keyed format. Reject unknown formats without retrying them
as legacy data.
