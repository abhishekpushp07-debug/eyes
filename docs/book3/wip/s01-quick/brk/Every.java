import java.util.*;
import java.util.stream.*;
import org.junit.runner.*;
import org.junit.runner.manipulation.Filter;

/** Every.java 1-14,20 class... : the untouched code first, then each break; one line for each, which tests noticed it. */
public class Every {
    public static void main(String[] a) throws Exception {
        List<Integer> all = new ArrayList<>(List.of(0));
        for (String part : a[0].split(",")) {
            String[] ends = part.split("-");
            for (int n = Integer.parseInt(ends[0]); n <= Integer.parseInt(ends[ends.length - 1]); n++) all.add(n);
        }
        Class<?>[] tests = new Class<?>[a.length - 1];
        for (int i = 1; i < a.length; i++) tests[i - 1] = Class.forName(a[i]);
        String skip = System.getenv().getOrDefault("SKIP", ""); // A test that needs what only Gradle lays out.
        Filter wanted = new Filter() {
            public boolean shouldRun(Description d) { return !d.isTest() || !skip.equals(d.getMethodName()); }
            public String describe() { return "all but " + skip; }
        };
        java.io.PrintStream out = System.out;
        System.setOut(new java.io.PrintStream(java.io.OutputStream.nullOutputStream()));
        for (int n : all) {
            studio.kernel.Brk.n = n;
            long t = System.nanoTime();
            Result r = new JUnitCore().run(Request.classes(tests).filterWith(wanted));
            String red = r.getFailures().stream().map(f -> f.getDescription().getMethodName()).distinct().limit(4).collect(Collectors.joining(", "));
            out.println(n + (r.wasSuccessful() ? " GREEN " : " red   ") + r.getRunCount() + " tests " + (System.nanoTime() - t) / 1000000 + " ms " + red);
            if (n == 0 && !r.wasSuccessful()) {
                r.getFailures().forEach(f -> out.println("  " + f.getDescription() + "\n  " + String.valueOf(f.getMessage()).lines().limit(12).collect(Collectors.joining("\n  "))));
                System.exit(1);
            }
        }
        System.exit(0);
    }
}
