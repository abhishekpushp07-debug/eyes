package studio.kernel;

/** Takes the place of the Kotlin object Brk in front of the class path, so that one process can run every break. */
public final class Brk {
    public static final Brk INSTANCE = new Brk();
    public static volatile int n;

    public boolean on(int i) {
        return n == i;
    }
}
