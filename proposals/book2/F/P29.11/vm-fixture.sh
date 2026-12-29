# Sourced by clock-check.sh. Keep actual VM acceptance and routing for deadline inputs.
vm="$engine/vm"
sed -n -e '/^package /p' -e '/^import studio.engine.world.\(Status\|World\)$/p' \
    -e '/^import studio.kernel./p' -e '/^import studio.script.model.ir.EpisodePack$/p' \
    -e '/^public sealed interface Block {/,/^}/p' -e '/^public data class Step(/,/^) {/p' \
    -e '/^public object Vm {/,/^private fun invalid/ { /^private fun invalid/!p; }' \
    -e '/^private fun invalid/,+1p' -e '/^internal fun Execution.runRecorded/,/^}/p' \
    -e '/^internal fun Execution.snapshot/,+1p' "$vm/Vm.kt" \
    | sed 's/PersistentList/List/g; s/persistentListOf/listOf/g; s/^) {$/)/' > "$out/Vm.kt"
sed -n -e '/^package /p' -e '/^import studio.engine.world.World$/p' \
    -e '/^public data class Journal(/,/^}/ { /@/!p; }' "$vm/Journal.kt" \
    | sed 's/PersistentList/List/g; s/persistentListOf/listOf/g; s/inputs.adding(input)/inputs + input/' > "$out/Journal.kt"
# Choose and Timeout use the identity branch in Journal.asReference.
echo 'private fun Input.asReference(before: World, after: World) = this' >> "$out/Journal.kt"
sed -n -e '/^package /p' -e '/^import studio.script.model.ir.InteractionDef$/p' \
    -e '/^internal fun Execution.accept/,/^        }$/ { /val issue =/d; / -> /{ /Input.\(Choose\|Timeout\|Send\)/!d; }; p; }' \
    -e '/^internal fun Execution.open/,/^}/p' "$vm/Apply.kt" \
    | sed '/^        }$/a}
        s/Input.Send -> send()/Input.Send -> return "Unsupported"/' > "$out/Apply.kt"
sed '/^import kotlinx.serialization.json./d' "$vm/ResolveDialog.kt" > "$out/ResolveDialog.kt"
sed -i '/^    val interaction:/a\    val optional: Set<Int> = emptySet(),' "$out/Pending.kt"
sed -i '/^    val pending:/a\    val picks: List<Int> = emptyList(),\n    val skipped: Int = 0,' "$out/World.kt"
