package studio.services.core

import java.nio.file.Files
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
            println("OK EntitlementsTest: single records, invalid batches, explicit removals, grants")
        } finally {
            dir.toFile().deleteRecursively()
        }
    }
}
