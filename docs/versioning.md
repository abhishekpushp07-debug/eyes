# Title and engine versioning

A title increments its integer `version` on every published change. Releases of a title can ship independently of app releases.

The title declares the lowest engine API it requires in `engineApi`. The engine accepts its current API and the older APIs it still supports. A title can raise its requirement when it needs a newer engine feature.

Each pack carries the content hash of the inputs used to compile it. The version identifies the published title release and the hash identifies its compiled content.

| Change | What happens to an existing save |
| --- | --- |
| Wording change. Edit the text of existing script lines. | The save remains valid and play resumes from the same point. |
| Structure change. Add, remove or reorder script lines. | Play restarts the current episode with the carried state intact. |
| Breaking change. Remove or rename a pin ID or a flag set by an earlier episode. | The writer signs off before publication. The writer and engineer agree on a migration or a restart before release. |
