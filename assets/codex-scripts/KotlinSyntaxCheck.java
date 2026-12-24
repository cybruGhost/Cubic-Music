import java.nio.file.Files;
import java.nio.file.Path;
import org.jetbrains.kotlin.cli.jvm.compiler.EnvironmentConfigFiles;
import org.jetbrains.kotlin.cli.jvm.compiler.KotlinCoreEnvironment;
import org.jetbrains.kotlin.config.CompilerConfiguration;
import org.jetbrains.kotlin.com.intellij.openapi.util.Disposer;
import org.jetbrains.kotlin.com.intellij.psi.PsiErrorElement;
import org.jetbrains.kotlin.com.intellij.psi.util.PsiTreeUtil;
import org.jetbrains.kotlin.psi.KtPsiFactory;

class KotlinSyntaxCheck {
    public static void main(String[] paths) throws Exception {
        var disposable = Disposer.newDisposable();
        int errors = 0;
        try {
            var environment = KotlinCoreEnvironment.createForProduction(
                disposable, new CompilerConfiguration(), EnvironmentConfigFiles.JVM_CONFIG_FILES);
            var factory = new KtPsiFactory(environment.getProject(), false);
            for (String name : paths) {
                var text = Files.readString(Path.of(name)).replace("\r\n", "\n").replace("\r", "\n");
                if (text.startsWith("\uFEFF")) text = text.substring(1);
                var file = factory.createFile(Path.of(name).getFileName().toString(), text);
                for (var error : PsiTreeUtil.collectElementsOfType(file, PsiErrorElement.class)) {
                    long line = text.substring(0, error.getTextOffset()).chars().filter(c -> c == '\n').count() + 1;
                    if (errors < 50) System.out.println(name + ":" + line + ": " + error.getErrorDescription());
                    errors++;
                }
            }
        } finally {
            Disposer.dispose(disposable);
        }
        System.out.println("Syntax checked " + paths.length + " Kotlin files; errors=" + errors);
        if (errors > 0) System.exit(1);
    }
}
