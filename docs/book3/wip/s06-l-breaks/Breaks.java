import java.util.concurrent.*;
import org.junit.runner.*;
import org.junit.runner.notification.Failure;

/** One Java, many breaks: name|Class,Class for each argument. The switch is read each time the code runs. */
public class Breaks {
    public static void main(String[] items) throws Exception {
        for (String item : items) {
            String name = item.substring(0, item.indexOf('|'));
            String[] names = item.substring(name.length() + 1).split(",");
            Class<?>[] classes = new Class<?>[names.length];
            for (int i = 0; i < names.length; i++) classes[i] = Class.forName(names[i], false, Breaks.class.getClassLoader());
            if (name.equals("none")) System.clearProperty("studio.break"); else System.setProperty("studio.break", name);
            long begun = System.currentTimeMillis();
            Result[] got = new Result[1];
            Thread t = new Thread(() -> got[0] = new JUnitCore().run(classes), "breaks");
            t.setDaemon(true); t.start(); t.join(Long.getLong("break.wait", 420_000L));
            long s = (System.currentTimeMillis() - begun) / 1000;
            if (got[0] == null) { System.out.println("### HANGS " + item + " [" + s + " s]"); System.out.flush(); Runtime.getRuntime().halt(3); }
            Result r = got[0];
            System.out.println("### " + (r.wasSuccessful() ? "green" : "RED  ") + " " + name + " " + short_(names) + " " + r.getRunCount() + " tests, " + r.getFailureCount() + " red [" + s + " s]");
            int n = 0;
            for (Failure f : r.getFailures()) if (n++ < 5) System.out.println("###      " + f.getDescription().getMethodName() + ": " + first(f.getMessage()));
            System.out.flush();
        }
        Runtime.getRuntime().halt(0);
    }
    static String short_(String[] names) { StringBuilder b = new StringBuilder(); for (String n : names) b.append(n.substring(n.lastIndexOf('.') + 1)).append(' '); return b.toString().trim(); }
    static String first(String m) { if (m == null) return "(no words)"; m = m.replace('\n', ' '); return m.length() > 300 ? m.substring(0, 300) : m; }
}
