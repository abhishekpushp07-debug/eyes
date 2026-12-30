import org.junit.internal.TextListener;
import org.junit.runner.JUnitCore;

/** Runs the classes named. Unlike JUnitCore it does not start their static part itself: that belongs into Robolectric, as with Gradle. */
public class Parts {
    public static void main(String[] names) throws ClassNotFoundException {
        Class<?>[] classes = new Class<?>[names.length];
        for (int i = 0; i < names.length; i++) {
            classes[i] = Class.forName(names[i], false, Parts.class.getClassLoader());
        }
        JUnitCore core = new JUnitCore();
        core.addListener(new TextListener(System.out));
        System.exit(core.run(classes).wasSuccessful() ? 0 : 1);
    }
}
