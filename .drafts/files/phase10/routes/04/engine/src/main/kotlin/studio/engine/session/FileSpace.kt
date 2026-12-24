package studio.engine.session

/** A single private directory. Rename either replaces its target atomically or leaves both names unchanged. */
public interface FileSpace {
    public fun read(name: String): ByteArray?

    public fun writeTemp(
        name: String,
        bytes: ByteArray,
    )

    public fun sync(name: String)

    public fun rename(
        from: String,
        to: String,
    ): Boolean

    public fun delete(name: String)

    public fun list(): List<String>
}
