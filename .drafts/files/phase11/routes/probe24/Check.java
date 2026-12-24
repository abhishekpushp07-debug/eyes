import kotlinx.validation.api.KotlinSignaturesLoadingKt;
import java.util.Collections;
import java.util.jar.JarFile;
public class Check {
    public static void main(String[] args) throws Exception {
        try (var source = new JarFile(args[0])) {
            var all = KotlinSignaturesLoadingKt.loadApiFromJvmClasses(source, path -> true);
            var open = KotlinSignaturesLoadingKt.filterOutNonPublic(all, Collections.emptyList(), Collections.emptyList());
            KotlinSignaturesLoadingKt.dump(open, System.out);
        }
    }
}
