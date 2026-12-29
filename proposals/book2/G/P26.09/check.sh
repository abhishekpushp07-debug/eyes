#!/usr/bin/env bash
set -euo pipefail
lib=$(realpath "$1")
base=$(realpath "$2")
core=$(realpath "$3")
cd "$(dirname "$0")"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
model="$base/script/model/src/main/kotlin/studio/script/model"
vm="$base/engine/src/main/kotlin/studio/engine/vm"
item="$vm/../world/Item.kt"
session="$vm/../session"
dir="$vm/../director"
director="$dir/Director.kt"
reading=../P26.05/script/model/src/main/kotlin/studio/script/model/ir/ReadingTargets.kt

# Check the source before isolating declarations. Never apply these filters to the repository.
echo "88ff6fdb2d6566eed217d04d302644a537939419 $session/SessionActor.kt
df4e8a210ad05577f0f5f7b24239b4c58a2132a3 $session/SessionPlayback.kt
451109aecc5d8021733a0b01c3185c903466ac2c $session/MountedControls.kt
8dcae2657c38e39821e3c63af6bee05dae3041d7 $session/SessionPublication.kt
8726d7389162ff50dc8fbf47ba73d02c5a974f24 $session/Navigation.kt
3cf40fc3112d74a59eb25817af05dd18002b0f78 $dir/RestorePlayback.kt
7eb6c371f9283692e1a312a002b89176618ed48e $dir/RevealLoop.kt
8905d9e7b480217ae4da061328f11142f3f81190 $model/Apps.kt
d069aed6aafe3ccee1bdeddd3adefd5ee5a10ff1 $vm/Input.kt
cf5feea898e148ce51b6e5a14211af8cf3415653 $item
4129de6ee2951f1de218d9e16e7d26c70ac715f7 $vm/Emit.kt
02ca14ef7b35c0d9d767f801591b0bbea4d5bbe6 $vm/Journal.kt
cecbcbd8e082b7188a46aff3220823d42422be6d $director
3303a51229f44df81170d29a07ef1b9596715f35 $session/TitleSession.kt
3af7d19afb870c4d4485a1fa46e3e60b2f5197aa $session/SessionState.kt" |
while read -r expected file; do
    [[ $(git hash-object "$file") == "$expected" ]] || { echo "Wrong revision: $file" >&2; exit 1; }
done
sed '/import studio.kernel.ValidationScope/d; /^internal fun ValidationScope/,$d' "$model/Apps.kt" > "$out/Apps.kt"
sed -n '/^package /,/^}/p' "$vm/Input.kt" |
    sed '/^import kotlinx/d; /@Serializable/d; /@SerialName/d' > "$out/Input.kt"
sed '/^import kotlinx/d; /^import studio.engine.save.SavedList/d; /@Serializable/d' "$vm/Journal.kt" > "$out/Journal.kt"
sed 's/^import kotlinx.collections.immutable\./import studio.engine.vm./' "$item" > "$out/Item.kt"

# Keep the actual director state, decision gate and public writer forwarding method.
sed -e '/^import kotlinx.collections/d' -e '/^import kotlinx.coroutines/d' -e '/^import kotlinx.serialization/d' \
    -e '/^@Serializable/d' -e '/^public interface Director {/,/^}/d' -e 's/PersistentList/List/g' \
    -e 's/PersistentMap/Map/g' -e 's/persistentListOf/listOf/g' -e 's/persistentMapOf/mapOf/g' \
    "$director" > "$out/Director.kt"
source producer/slice.sh

jvm=(java -Xmx448m -XX:ActiveProcessorCount=2 -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -Djava.io.tmpdir="$out")
compile=("${jvm[@]}" -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Werror)
cp="$core:$lib/kotlin-stdlib-2.5.0.jar"
"${compile[@]}" -classpath "$cp" "$base/kernel/src/main/kotlin/studio/kernel"/{FlagExpr,Fold,Ids,Outcome,Problem,SourceRef,StoryTime}.kt \
    "$model"/{FrozenCollections,IdSerializers}.kt "$model"/ir/{ArgumentTargets,Body,Interaction,IrSerializers,LogRowTarget,Op,Target}.kt \
    "$reading" "$out/Apps.kt" -d "$out/model.jar"
cp="$out/model.jar:$cp:$lib/kotlinx-coroutines-core-jvm-1.11.0.jar:$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar"
cp="$cp:$lib/kotlin-test-2.5.0.jar:$lib/kotlin-test-junit-2.5.0.jar"
"${compile[@]}" -classpath "$cp" "$out"/{Input,Journal,Item,Director,Shell,Loop}.kt "$session/SessionPublication.kt" "$vm/Emit.kt" fixture engine/src/main/kotlin -d "$out/engine.jar"
cp="$out/engine.jar:$cp"
"${compile[@]}" -classpath "$cp" ui/phone/src/main/kotlin ui/phone/src/test/kotlin host -d "$out/phone.jar"
"${jvm[@]}" -cp "$out/phone.jar:$cp" org.junit.runner.JUnitCore studio.ui.phone.AppInfoPageTest \
    studio.engine.vm.AppJournalTest studio.ui.phone.SessionAppInfoTest
