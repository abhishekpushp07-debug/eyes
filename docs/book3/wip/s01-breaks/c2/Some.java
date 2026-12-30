import org.junit.runner.*;
public class Some {
  public static void main(String[] a) throws Exception {
    int red = 0;
    for (String n : a) {
      String[] p = n.split("#"); long t = System.nanoTime();
      Class<?> c = Class.forName(p[0]);
      Result r = new JUnitCore().run(p.length > 1 ? Request.method(c, p[1]) : Request.aClass(c));
      if (!r.wasSuccessful()) red++;
      System.out.println((r.wasSuccessful() ? "OK " : "RED ") + n.substring(n.lastIndexOf('.') + 1) + " " + r.getRunCount() + " tests " + (System.nanoTime() - t) / 1000000 + " ms");
      r.getFailures().forEach(f -> { String m = String.valueOf(f.getMessage()); System.out.println("  " + f.getDescription().getMethodName() + ": " + m.substring(0, Math.min(220, m.length())).replace("\n", " ")); });
    }
    System.out.println("RESULT " + red + " red");
    System.exit(0);
  }
}
