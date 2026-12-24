import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;

public class CheckPatterns {
    public static void main(String[] args) throws Exception {
        Path root = Path.of(args[0]).toAbsolutePath();
        String source = Files.readString(root.resolve("build-logic/convention/src/main/kotlin/CheckSecretsTask.kt"));
        Matcher matcher = Pattern.compile("Regex\\(\"\"\"(.*?)\"\"\"\\)").matcher(source);
        ArrayList<Pattern> tests = new ArrayList<>();
        while(matcher.find()) tests.add(Pattern.compile(matcher.group(1)));
        if (tests.size()!=3) throw new IllegalStateException("Review updated patterns");
        ProcessBuilder pb = new ProcessBuilder("git","ls-files","--cached","--others","--exclude-standard","-z");
        pb.environment().put("GIT_OPTIONAL_LOCKS","0");
        Process files = pb.directory(root.toFile()).start();
        String[] list = new String(files.getInputStream().readAllBytes(),StandardCharsets.UTF_8).split("\u0000");
        if(files.waitFor()!=0)throw new IOException("file list failed");
        int scanned=0,restricted=0,binary=0,problems=0,ignored=0;
        for(String entry:list) {
            if (("/"+entry).contains("/builders/")) { restricted++; continue; }
            Path path = root.resolve(entry);
            if(args.length>1 && Files.isRegularFile(Path.of(args[1],entry))) path=Path.of(args[1],entry);
            if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) { ignored++; continue; }
            try(BufferedInputStream input = new BufferedInputStream(Files.newInputStream(path))){
                input.mark(8192);
                byte[] intro = input.readNBytes(8192);
                boolean text=true;
                for(byte b:intro) if(b==0){text=false;break;}
                if(!text){binary++; continue;}
                input.reset();
                scanned++;
                try(BufferedReader reader = new BufferedReader(new InputStreamReader(input,StandardCharsets.UTF_8))){
                    int n=0;
                    for(String line;(line=reader.readLine())!=null;){
                        n++;
                        for(int i=0; i<tests.size(); i++){
                            if(tests.get(i).matcher(line).find()){
                                problems++;
                                String file=entry.startsWith("titles/") ? "[title data]" : entry;
                                System.out.println(file+":"+n+" detector "+(i+1));
                                break;
                            }
                        }
                    }
                }
            }
        }
        System.out.println("Patterns "+tests.size()+", scanned "+scanned+", binary "+binary+", restricted "+restricted+", other "+ignored+", findings "+problems);
        if(problems!=0)System.exit(1);
    }
}
