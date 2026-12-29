package studio.services.core

import java.nio.file.Files
import java.nio.file.Path
import studio.services.core.pay.*
import studio.services.core.pay.EntitlementSource.Grant
import studio.services.core.pay.EntitlementSource.Purchase

object EntitlementsTest {
    @JvmStatic fun main(args: Array<String>) {
        val dir = Files.createTempDirectory("entitlement-test")
        try {
            val file = dir.resolve("owned")
            val a = TitleId("alpha")
            val b = TitleId("beta")
            val x = ProductId("x")
            val y = ProductId("y")
            val rows = mutableMapOf(1 to emptySet(), 2 to setOf(x), 3 to setOf(y), 4 to setOf(x, y))
            val catalogue = mapOf(a to rows, b to mapOf(2 to setOf(y)))
            val proof = Purchase("pass-x", "synthetic")
            fun store(build: Build = Build.Release) =
                EntitlementStore(file, catalogue, build, mapOf(y to Grant("fixture"))) { id, p ->
                    id == x && p == proof
                }
            val disk = store()
            val before = disk.read()
            check(before.covers(a, 1) && !before.covers(a, 2) && before.owned().isEmpty())
            check(!before.covers(a, 7) && !before.covers(TitleId("?"), 1))
            check(!disk.record(y, proof) && !Files.exists(file))
            check(disk.record(x, proof) && disk.record(x, proof))
            val after = store().read()
            check(!before.covers(a, 2) && after.covers(a, 2) && after.covers(a, 4))
            check(after.owned() == setOf(x) && !after.covers(b, 2) && !after.covers(a, 3))
            check(store(Build.Beta).read().covers(b, 2) && store(Build.Internal).read().covers(a, 3))
            val beta = store(Build.Beta).read()
            check(beta.owned() == setOf(x, y) && beta.purchased() == setOf(x))
            check(beta.productsFor(a, 1) == emptySet<ProductId>() && beta.productsFor(a, 7) == null)
            check(beta.productsFor(a, 4) == setOf(x, y))
            rows[3] = emptySet()
            check(!after.covers(a, 3) && !disk.read().covers(a, 3))
            val bytes = Files.readAllBytes(file)
            Files.write(file, bytes.clone().apply { this[lastIndex] = 0x21 })
            check(disk.read().owned().isEmpty())
            check(store(Build.Beta).read().purchased().isEmpty())
            Files.write(file, bytes.copyOf(12))
            check(disk.read().owned().isEmpty())
            Files.write(file, bytes)
            val secondProof = Purchase("pass-y", "synthetic")
            val partial = EntitlementStore(file, mapOf(b to mapOf(2 to setOf(y)))) { id, p ->
                (id == x && p == proof) || (id == y && p == secondProof)
            }
            check(partial.read().owned().isEmpty())
            check(partial.record(y, secondProof) && partial.read().owned() == setOf(y))
            val both = EntitlementStore(file, catalogue, Build.Internal, mapOf(y to Grant("fixture"))) { id, p ->
                (id == x && p == proof) || (id == y && p == secondProof)
            }
            check(both.read().purchased() == setOf(x, y))
            check(disk.read().owned() == setOf(x))
            check(disk.remove(x, Removal.Refunded) == Removal.Refunded)
            check(disk.read().owned().isEmpty() && disk.remove(x, Removal.Revoked) == null)
            check(store(Build.Internal).read().purchased().isEmpty() && beta.purchased() == setOf(x))
            check(both.record(x, proof))
            val original = Files.readAllBytes(file)
            val drop = mapOf(x to Removal.Refunded)
            check(!both.reconcile(mapOf(x to proof, y to proof), emptyMap()))
            check(!both.reconcile(mapOf(y to secondProof), emptyMap()))
            check(!both.reconcile(mapOf(x to proof), drop))
            check(Files.readAllBytes(file).contentEquals(original))
            check(both.reconcile(mapOf(y to secondProof), drop))
            check(both.read().purchased() == setOf(y))
            check(both.reconcile(emptyMap(), mapOf(y to Removal.Revoked)))
            check(both.read().purchased().isEmpty() && both.read().owned() == setOf(y))
            formatChanges(dir.resolve("version"))
            replacement(dir.resolve("replacement"))
            capacity(dir.resolve("full"))
            println("OK EntitlementsTest: single records, invalid batches, explicit removals, grants, replacement, capacity")
        } finally {
            dir.toFile().deleteRecursively()
        }
    }

    private fun formatChanges(file: Path) {
        val title = TitleId("fixture")
        val pass = ProductId("pass")
        val proof = Purchase("receipt", "fixture")
        val catalogue = mapOf(title to mapOf(1 to emptySet(), 2 to setOf(pass)))
        fun store(build: Build = Build.Release) =
            EntitlementStore(file, catalogue, build, mapOf(pass to Grant("fixture"))) { id, row ->
                id == pass && row == proof
            }

        check(store().record(pass, proof))
        val original = Files.readAllBytes(file)
        val newer = original.clone().apply { this[3] = 2 }
        Files.write(file, newer)
        check(store().read().covers(title, 1) && !store().read().covers(title, 2))
        val beta = store(Build.Beta).read()
        check(beta.covers(title, 2) && beta.purchased().isEmpty())
        check(!store().record(pass, proof)) { "downgrade overwrote newer ownership" }
        check(!store().reconcile(mapOf(pass to proof), emptyMap()))
        check(!store().reconcile(emptyMap(), emptyMap()))
        check(store().remove(pass, Removal.Refunded) == null)
        check(Files.readAllBytes(file).contentEquals(newer))

        Files.write(file, original.copyOf(original.size - 1))
        check(store().read().purchased().isEmpty())
        check(store().reconcile(mapOf(pass to proof), emptyMap()))
        check(store().read().purchased() == setOf(pass))
        check(Files.readAllBytes(file).contentEquals(original))
    }

    private fun replacement(file: Path) {
        val title = TitleId("fixture")
        val old = ProductId("old")
        val next = ProductId("next")
        val proofs = listOf(old, next).associateWith { Purchase(it.value, "fixture") }
        fun catalogue(passes: Set<ProductId>) =
            EntitlementStore(file, mapOf(title to mapOf(2 to passes))) { id, proof -> proofs[id] == proof }

        check(catalogue(setOf(old)).record(old, proofs.getValue(old)))
        val original = Files.readAllBytes(file)
        val current = catalogue(setOf(next))
        val incoming = mapOf(next to proofs.getValue(next))
        check(!current.read().covers(title, 2) && current.read().purchased().isEmpty())
        check(!current.reconcile(incoming, emptyMap()))
        for (reason in Removal.entries) {
            check(!current.reconcile(incoming, mapOf(old to reason))) { "stale batch $reason" }
            check(current.remove(old, reason) == null) { "stale removal $reason" }
            check(Files.readAllBytes(file).contentEquals(original))
        }
        val reasons = mutableMapOf<ProductId, Removal>()
        val changing = EntitlementStore(file, mapOf(title to mapOf(2 to setOf(old, next)))) { id, proof ->
            reasons[old] = Removal.Revoked
            proofs[id] == proof
        }
        check(!changing.reconcile(incoming, reasons))
        check(reasons.isNotEmpty() && Files.readAllBytes(file).contentEquals(original))
        check(current.record(next, proofs.getValue(next)) && current.read().purchased() == setOf(next))
        val restored = catalogue(setOf(old, next))
        check(restored.read().purchased() == setOf(old, next))
        check(restored.reconcile(incoming, mapOf(old to Removal.Refunded)))
        check(restored.read().purchased() == setOf(next) && !catalogue(setOf(old)).read().covers(title, 2))
    }

    private fun capacity(file: Path) {
        val title = TitleId("full")
        val proofs = (1..4096).associate { ProductId("p$it") to Purchase("p$it", "fixture") }
        val kept = proofs.keys.first()
        val renewed = Purchase(kept.value, "renewed")
        val extra = ProductId("extra")
        val incoming = Purchase(extra.value, "fixture")
        fun catalogue(ids: Set<ProductId>) = EntitlementStore(file, mapOf(title to mapOf(2 to ids))) { id, proof ->
            proof == proofs[id] || (id == kept && proof == renewed) || (id == extra && proof == incoming)
        }
        check(catalogue(proofs.keys).reconcile(proofs, emptyMap()))
        val original = Files.readAllBytes(file)
        val current = catalogue(setOf(kept, extra))
        check(!current.record(extra, incoming))
        check(Files.readAllBytes(file).contentEquals(original))
        check(current.record(kept, renewed))
        check(!Files.readAllBytes(file).contentEquals(original))
        check(catalogue(proofs.keys).read().purchased() == proofs.keys)
    }
}
