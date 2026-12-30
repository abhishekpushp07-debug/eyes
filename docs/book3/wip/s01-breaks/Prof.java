import java.nio.file.*;
public class Prof {
  public static void main(String[] a) throws Exception {
    for (String n : a) {
      long t = System.nanoTime();
      var r = new studio.sim.SimStudio(Path.of("/home/user/s01-c")).roads(n);
      System.out.println(n + " " + (System.nanoTime() - t) / 1000000 + " ms");
      r.lines().forEach(System.out::println);
    }
  }
}
