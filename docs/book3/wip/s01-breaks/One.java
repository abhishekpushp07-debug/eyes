import org.junit.runner.*;
public class One {
  public static void main(String[] a) throws Exception {
    for (int i = 1; i < a.length; i++) {
      long t = System.nanoTime();
      Result r = new JUnitCore().run(Request.method(Class.forName(a[0]), a[i]));
      System.out.println(a[i] + (r.wasSuccessful() ? " OK " : " RED ") + (System.nanoTime() - t) / 1000000 + " ms");
      r.getFailures().forEach(f -> { System.out.println(f.getMessage()); String[] s = f.getTrace().split("\n"); int n = 0; for (String l : s) if (l.contains("studio.") && n++ < 12) System.out.println(l); });
    }
    System.exit(0);
  }
}
