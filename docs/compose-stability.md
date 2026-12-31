# The Compose stability promise

The Compose compiler reads [the stability configuration](../config/compose_stability.conf)
for every Studio Compose module. It can skip a call when stable arguments compare
equal. Changing an object in place can therefore leave the screen showing stale data.

Classes in `studio.kernel`, `studio.script.model`, `studio.engine.world` and
`studio.engine.query` must be deeply immutable. These are exact package names.
Review a new subpackage separately before opting it in.

- Use `val` only. Every value reachable from a snapshot must also be immutable.
- Use immutable collections, including those in `kotlinx.collections.immutable`.
  A read-only interface over someone else's mutable list is unsafe. Copy inputs
  into immutable storage and never expose a mutable backing object.
- `FloorPlan`, `PlanPoint` and the parts of `FieldBrief` are in by name, class by class:
  the pack makes them once, and nobody holds the lists inside them.
- `PaperBox`, `PaperFolds`, `PaperRelief`, `PaperSize`, `TornEdge`, `TypeHabits` and `Papers.Sheet` are in by name too: the pack
  or the engine makes them once for a question, and nobody holds the lists inside them.
- Keep mutable services outside these packages. Publish a new value for each
  change so that equality and the rendered result stay in sync.

The `MutableStableApi` detekt rule rejects public `var` properties (including
primary constructor properties), `MutableList`, `MutableMap`, `MutableSet`
and `Array` in Studio's stable signatures. Review and test ownership of nested
values, private storage and collection inputs as well. The signature check
alone cannot prove deep immutability.
