# Optional model keys

Pass a resolved block through the original validation first. Leave the original emitter
untouched when no extension keys occur. Keep the order of the states. Each needs a unique
id, a script or lexicon label reference, and two or more distinct resolved stills.
Use show and hide for disjoint sets of uniquely resolved nodes, or alternate for a
different inspected asset. A state can retain the unchanged base. With light = "held",
mark a still raking in each state, or in the base list when states are absent.
Supply longest in metres for scale = true.

Use one question map entry per region. Union all its onlyIn sets, with unrestricted
use taking precedence as null. Reject unknown state ids. Keep the fallback selectable
on at least one still in every applicable state. Use the same coordinates for all
bounds. The smallest state sphere expanded 5% must contain all others. Use the first
on a tie. Provide one inspected cost per canonical asset id. Include the base and
alternate models with textures. Apply the P37.01 aggregate ceilings.

For a base-file state, intersect the inspector's named material variants with those
the target loader can apply and restore. Pass that intersection as applicableVariants.
Absent capability information gives an empty set. Reject a blank or unknown variant
and reject variants on alternate assets before publishing. Omission restores the
base materials. The loader capability adapter and actual file inspection remain pending.
