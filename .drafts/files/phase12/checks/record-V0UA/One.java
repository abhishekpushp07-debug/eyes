import org.junit.runner.*;
public class One {
 public static void main(String[] args) throws Exception {
  Result r=new JUnitCore().run(Request.method(Class.forName(args[0]),args[1]));
  for (var ex :r.getFailures()) ex.getException().printStackTrace();
  System.out.printf("Tests %d failures %d ignored %d%n",r.getRunCount(),r.getFailureCount(),r.getIgnoreCount());
  if(!r.wasSuccessful() || r.getRunCount()!=1 || r.getIgnoreCount()>0) System.exit(1);
 }
}
