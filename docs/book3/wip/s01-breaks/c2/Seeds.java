import studio.sim.TitleRoadsTest;
/** Seeds <from> <to>: every made-up season by itself, so that one disagreement does not hide the next. */
public class Seeds {
  static boolean busy() { try { return new ProcessBuilder("pgrep", "-f", "tools/book3/g.sh").start().waitFor() == 0; } catch (Exception e) { return false; } }
  public static void main(String[] a) {
    int from = Integer.parseInt(a[0]), to = Integer.parseInt(a[1]), bad = 0; long stuck = 0, t = System.nanoTime();
    var test = new TitleRoadsTest();
    for (int s = from; s < to; s++) {
      try { stuck += test.compare(new kotlin.ranges.IntRange(s, s)); }
      catch (Throwable e) { bad++; String m = String.valueOf(e); System.out.println("RED seed " + s + " " + m.substring(0, Math.min(400, m.length()))); }
      if ((s + 1) % 50 == 0 && busy()) { System.out.println("STOPPED after " + (s + 1) + " seeds, a build has begun, " + bad + " red"); System.exit(3); }
      if ((s + 1) % 100 == 0) System.out.println((s + 1) + " seeds, " + bad + " red, " + stuck + " stuck places, " + (System.nanoTime() - t) / 1000000000 + " s, heap " + (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) / 1048576 + " MB");
    }
    System.out.println("SLICE " + from + ".." + (to - 1) + " over, red " + bad);
    System.exit(0);
  }
}
