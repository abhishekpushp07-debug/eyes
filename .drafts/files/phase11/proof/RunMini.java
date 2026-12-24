import java.nio.file.*;
import studio.sim.*;
class RunMini {
 public static void main(String[] args) throws Exception{
   var output=Path.of(args[0]);
   var result=new SimStudio(Path.of(".")).run(new SimRequest("mini",50,1L,null),output);
   if(!result.getSuccessful()) throw new IllegalArgumentException();
   System.out.println(Files.readString(output.resolve("index.md")));
 }
}
