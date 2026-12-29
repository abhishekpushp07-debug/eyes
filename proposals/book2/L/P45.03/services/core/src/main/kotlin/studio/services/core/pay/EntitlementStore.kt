package studio.services.core.pay

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import studio.services.core.pay.EntitlementSource.Grant
import studio.services.core.pay.EntitlementSource.Purchase

private const val FORMAT_VERSION = 1
private const val MAX_PURCHASES = 4096

/**
 * One writer per private no-backup file. Verify provenance and product binding independently
 * of current catalogue membership. Reject malformed proofs with false, never an exception.
 */
class EntitlementStore(
    private val file: Path,
    catalogue: Map<TitleId, Map<Int, Set<ProductId>>>,
    build: Build = Build.Release,
    grants: Map<ProductId, Grant> = emptyMap(),
    private val verify: (ProductId, Purchase) -> Boolean,
) {
    private val access = catalogue.mapValues { (_, rows) -> rows.mapValues { it.value.toSet() } }
    private val products = access.values.flatMap { it.values.flatten() }.toSet()
    private val overrides = if (build == Build.Release) emptyMap() else grants.filterKeys { it in products }

    // An unfamiliar format cannot be treated as an empty account during a write.
    private fun verified(): MutableMap<ProductId, Purchase>? {
        val result = mutableMapOf<ProductId, Purchase>()
        try {
            DataInputStream(Files.newInputStream(file).buffered()).use { input ->
                if (input.readInt() != FORMAT_VERSION) return null
                val count = input.readInt()
                if (count !in 0..MAX_PURCHASES) return mutableMapOf()
                repeat(count) {
                    val id = ProductId(input.readUTF())
                    val proof = Purchase(input.readUTF(), input.readUTF())
                    if (verify(id, proof)) result[id] = proof
                }
                if (input.read() != -1) return mutableMapOf()
            }
        } catch (_: java.nio.file.NoSuchFileException) {
            return mutableMapOf()
        } catch (_: java.io.EOFException) {
            return mutableMapOf()
        } catch (_: java.io.UTFDataFormatException) {
            return mutableMapOf()
        }
        return result
    }

    private fun replace(held: Map<ProductId, Purchase>) {
        require(held.size <= MAX_PURCHASES)
        val dir = file.toAbsolutePath().parent
        Files.createDirectories(dir)
        val tmp = Files.createTempFile(dir, "owned-", ".tmp")
        try {
            FileOutputStream(tmp.toFile()).use { stream ->
                val out = DataOutputStream(stream.buffered())
                out.writeInt(FORMAT_VERSION)
                out.writeInt(held.size)
                for ((id, proof) in held) {
                    out.writeUTF(id.value)
                    out.writeUTF(proof.receipt)
                    out.writeUTF(proof.signature)
                }
                out.flush()
                stream.fd.sync()
            }
            Files.move(tmp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } finally {
            Files.deleteIfExists(tmp)
        }
    }

    @Synchronized fun read() = Entitlements(access, overrides + verified().orEmpty().filterKeys { it in products })

    @Synchronized fun record(id: ProductId, proof: Purchase): Boolean {
        if (id !in products || !verify(id, proof)) return false
        val held = verified() ?: return false
        if (held.size == MAX_PURCHASES && id !in held) return false
        if (held.put(id, proof) != proof) replace(held)
        return true
    }

    /** One complete account query. Require an explicit reason for every missing verified purchase. */
    @Synchronized fun reconcile(
        purchases: Map<ProductId, Purchase>,
        removals: Map<ProductId, Removal>,
    ): Boolean {
        if (purchases.size > MAX_PURCHASES || removals.size > MAX_PURCHASES) return false
        val next = purchases.toMap()
        val removed = removals.keys.toSet()
        // A stale decision cannot retire a purchase hidden from the current catalogue.
        if (!products.containsAll(removed)) return false
        if (next.any { (id, proof) -> id !in products || !verify(id, proof) }) return false
        val held = verified() ?: return false
        if (held.keys - next.keys != removed) return false
        if (held != next) replace(next)
        return true
    }

    @Synchronized fun remove(id: ProductId, reason: Removal): Removal? {
        if (id !in products) return null
        val held = verified() ?: return null
        if (held.remove(id) == null) return null
        replace(held)
        return reason
    }
}
