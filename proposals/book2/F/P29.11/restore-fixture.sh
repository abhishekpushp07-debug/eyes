# Sourced by clock-check.sh. Keep the pinned choice lookup, pack identity and replay/save fields used by restore.
sed -n -e '/^package /p' -e '/^import studio.kernel.\(TitleId\|SeasonId\)$/p' \
    -e '/^public data class EpisodeKey(/,/^)/p' \
    -e '/^public data class Cursor /,+1p' "$engine/world/World.kt" \
    | sed '/^public data class Cursor/i@ConsistentCopyVisibility' > "$out/Key.kt"
echo ')' >> "$out/Key.kt"
echo 'public data class Carry(val marker: Int = 0)' >> "$out/Key.kt"
sed -i '/^public data class World /a\    val episode: EpisodeKey = EpisodeKey(TitleId("test"), SeasonId("s"), 1),\n    val cursor: Cursor = Cursor(),' "$out/World.kt"
sed -i '/^    public val revealed: Int,/a\    internal val pack: studio.script.model.ir.EpisodePack? = null,' "$out/Revealed.kt"
sed -n -e '/^package /p' -e '/^public sealed interface Op {/p' -e '/^    public data class Ask(/,/^    ) : Op$/p' \
    "$model/ir/Op.kt" > "$out/Ask.kt"
echo '}' >> "$out/Ask.kt"
sed -n -e '/^package /p' -e '/^import studio.kernel.\(TitleId\|SeasonId\)$/p' \
    -e '/^public data class PackHeader(/,/^) {/ { /^public data class/p; /^    val \(title\|season\|episode\|contentHash\|structureHash\):/p; }' \
    "$model/ir/EpisodePack.kt" > "$out/Header.kt"
echo ')' >> "$out/Header.kt"
sed -n -e '/^package /p' -e '/^import studio.script.model.ir.\(EpisodePack\|Op\)$/p' \
    -e '/^internal fun EpisodePack.choiceDirection(/,/^}/p' "$vm/ResolveTool.kt" \
    | sed 's/: JsonObject?/: Map<String, Any>?/' > "$out/Direction.kt"
sed -n -e '/^package /p' -e '/^public data class DirectorSnapshot(/p' -e '/^    val \(revealed\|ended\):/p' \
    "$engine/director/DirectorSnapshot.kt" > "$out/Point.kt"
echo ')' >> "$out/Point.kt"
sed -n -e '/^package /p' -e '/^import .*\.\(TitleId\|DirectorSnapshot\|Journal\|EpisodeKey\|Carry\)$/p' \
    -e '/^public data class SaveFile(/,/^}/ { /val \(season\|view\|engineApi\|formatVersion\):/!p; }' \
    -e '/^public data class CurrentEpisode(/,/^)$/ { /@/!p; }' "$engine/save/SaveFile.kt" > "$out/Save.kt"
sed -n -e '/^package /p' -e '/^import .*\.\(SaveFile\|Step\|EpisodePack\|DirectorSnapshot\|Carry\)$/p' \
    -e '/^internal data class Restored(/,/^    val point:/p' "$engine/session/Restore.kt" > "$out/Restored.kt"
echo ')' >> "$out/Restored.kt"
