import java.util.*; import java.util.stream.*; import org.junit.runner.*; import org.junit.runner.notification.*;
/** All breaks in one warm machine. Every line of the input: number, tab, classes. A break that hangs ends the machine with 3, and the caller goes on behind it. */
public class Warm { public static void main(String[] args) throws Exception {
  for (String line : java.nio.file.Files.readAllLines(java.nio.file.Path.of(args[0]))) {
    String[] part = line.split("\t"); System.setProperty("cut", part[0]); Class<?>[] all = new Class<?>[part.length - 1];
    for (int i = 1; i < part.length; i++) all[i - 1] = Class.forName(part[i], false, Warm.class.getClassLoader());
    Thread dog = new Thread(() -> { try { Thread.sleep(180_000); System.out.println("@" + part[0] + "\tHUNG"); System.out.flush(); Runtime.getRuntime().halt(3); } catch (InterruptedException e) { } }); dog.setDaemon(true); dog.start();
    Result r = JUnitCore.runClasses(all); dog.interrupt();
    System.out.println("@" + part[0] + "\t" + r.getRunCount() + "\t" + r.getFailures().stream().map(f -> f.getDescription().getMethodName() + ": " + String.valueOf(f.getMessage()).split("\n")[0]).collect(Collectors.joining("\t"))); System.out.flush();
  } System.exit(0); } }
