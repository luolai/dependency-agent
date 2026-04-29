package com.getxiaomi.depagent.scanner;

import com.github.javaparser.ParseProblemException;
import com.github.javaparser.StaticJavaParser;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.ImportDeclaration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.LinkedHashSet;
import java.util.Set;

/** Extracts imported package prefixes from a module's Java sources. */
public class SourceImportScanner {

    private static final Logger log = LoggerFactory.getLogger(SourceImportScanner.class);

    public Set<String> scanModule(Path moduleDir) throws IOException {
        Set<String> imports = new LinkedHashSet<>();
        Path src = moduleDir.resolve("src");
        if (!Files.isDirectory(src)) return imports;

        Files.walkFileTree(src, new SimpleFileVisitor<Path>() {
            @Override
            public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
                String name = dir.getFileName() == null ? "" : dir.getFileName().toString();
                if (name.equals("target")) return FileVisitResult.SKIP_SUBTREE;
                return FileVisitResult.CONTINUE;
            }
            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                if (!file.getFileName().toString().endsWith(".java")) return FileVisitResult.CONTINUE;
                try {
                    CompilationUnit cu = StaticJavaParser.parse(file);
                    for (ImportDeclaration imp : cu.getImports()) {
                        String pkg = toPackage(imp);
                        if (pkg != null && !pkg.isEmpty()) imports.add(pkg);
                    }
                } catch (ParseProblemException e) {
                    log.debug("Skip unparseable {}: {}", file, e.getMessage());
                } catch (Exception e) {
                    log.debug("Skip {}: {}", file, e.getMessage());
                }
                return FileVisitResult.CONTINUE;
            }
        });
        return imports;
    }

    /**
     * Resolve an import statement to the package portion only.
     *
     * <pre>
     *   import a.b.C;            -> a.b
     *   import a.b.*;            -> a.b
     *   import static a.b.C.M;   -> a.b
     *   import static a.b.C.*;   -> a.b
     * </pre>
     */
    static String toPackage(ImportDeclaration imp) {
        String name = imp.getNameAsString();
        if (!imp.isAsterisk()) name = chop(name);
        if (imp.isStatic())    name = chop(name);
        return name;
    }

    private static String chop(String fqn) {
        int idx = fqn.lastIndexOf('.');
        return idx <= 0 ? "" : fqn.substring(0, idx);
    }
}
