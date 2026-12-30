import java.nio.file.*; import java.util.*; import java.util.concurrent.*;
import org.junit.runner.*; import org.junit.runner.notification.Failure;
/** Mut <ids or file> <classes...>: every break in one JVM, the first failures of each. */
public class Mut {
  public static void main(String[] a) throws Exception {
    List<String> ids = Files.exists(Path.of(a[0])) ? Files.readAllLines(Path.of(a[0])) : List.of(a[0].split(","));
    Class<?>[] cs = Arrays.stream(a).skip(1).map(n -> { try { return Class.forName(n); } catch (Exception e) { throw new RuntimeException(e); } }).toArray(Class[]::new);
    for (String id : ids) {
      if (id.isBlank()) continue;
      System.setProperty("brk", id); long t = System.currentTimeMillis();
      ExecutorService one = Executors.newSingleThreadExecutor(r -> { Thread x = new Thread(null, r, id, 1 << 26); x.setDaemon(true); return x; });
      try {
        Result r = one.submit(() -> new JUnitCore().run(cs)).get(180, TimeUnit.SECONDS);
        StringJoiner f = new StringJoiner(" | ");
        for (Failure x : r.getFailures().subList(0, Math.min(3, r.getFailureCount()))) f.add(x.getDescription().getTestClass().getSimpleName() + "." + x.getDescription().getMethodName());
        System.out.println((r.getFailureCount() == 0 ? "ALIVE " : "seen  ") + id + " " + r.getFailureCount() + "/" + r.getRunCount() + " " + (System.currentTimeMillis() - t) / 1000 + "s " + f);
      } catch (TimeoutException e) { System.out.println("HANGS " + id); }
      one.shutdownNow();
    }
    System.exit(0);
  }
}
