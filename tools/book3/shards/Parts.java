import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;
import org.junit.internal.TextListener;
import org.junit.runner.Description;
import org.junit.runner.JUnitCore;
import org.junit.runner.Result;
import org.junit.runner.notification.Failure;
import org.junit.runner.notification.RunListener;

/** Runs the classes named. Unlike JUnitCore it does not start their static part itself: that belongs into Robolectric, as with Gradle. */
public class Parts {
    public static void main(String[] names) throws ClassNotFoundException {
        Class<?>[] classes = new Class<?>[names.length];
        for (int i = 0; i < names.length; i++) {
            classes[i] = Class.forName(names[i], false, Parts.class.getClassLoader());
        }
        JUnitCore core = new JUnitCore();
        core.addListener(new TextListener(System.out));
        String results = System.getProperty("parts.results");
        if (results != null) core.addListener(new Results(Path.of(results)));
        System.exit(core.run(classes).wasSuccessful() ? 0 : 1);
    }

    /** What ran, written as Gradle writes it, for ledgerCheck. A Java that dies has written nothing, and no result proves nothing. */
    private static final class Results extends RunListener {
        private final Path folder;
        private final Map<Description, String> cases = new LinkedHashMap<>();

        Results(Path folder) {
            this.folder = folder;
        }

        @Override
        public void testStarted(Description test) {
            cases.putIfAbsent(test, "");
        }

        @Override
        public void testIgnored(Description test) {
            cases.put(test, "skipped");
        }

        @Override
        public void testAssumptionFailure(Failure failure) {
            cases.put(failure.getDescription(), "skipped");
        }

        @Override
        public void testFailure(Failure failure) {
            cases.put(failure.getDescription(), "failure");
        }

        @Override
        public void testRunFinished(Result result) {
            Map<String, Map<String, String>> classes = new TreeMap<>();
            cases.forEach((test, end) -> classes.computeIfAbsent(test.getClassName(), name -> new LinkedHashMap<>())
                .put(String.valueOf(test.getMethodName()), end));
            classes.forEach(this::write);
        }

        private void write(String name, Map<String, String> tests) {
            StringBuilder text = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
            text.append(String.format("<testsuite name=\"%s\" tests=\"%d\" skipped=\"%d\" failures=\"%d\" errors=\"0\">%n",
                plain(name), tests.size(), count(tests, "skipped"), count(tests, "failure")));
            tests.forEach((test, end) -> text.append(String.format("  <testcase name=\"%s\" classname=\"%s\">%s</testcase>%n",
                plain(test), plain(name), end.isEmpty() ? "" : "<" + end + "/>")));
            try {
                Files.createDirectories(folder);
                Files.writeString(folder.resolve("TEST-" + name + ".xml"), text.append("</testsuite>\n"));
            } catch (IOException broken) {
                throw new UncheckedIOException(broken);
            }
        }

        private static long count(Map<String, String> tests, String end) {
            return tests.values().stream().filter(end::equals).count();
        }

        private static String plain(String text) {
            return text.replaceAll("\\p{Cntrl}", " ").replace("&", "&amp;").replace("<", "&lt;").replace("\"", "&quot;");
        }
    }
}
