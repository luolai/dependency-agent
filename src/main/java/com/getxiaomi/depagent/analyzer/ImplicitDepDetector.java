package com.getxiaomi.depagent.analyzer;

import com.getxiaomi.depagent.model.DeclaredDependency;
import com.getxiaomi.depagent.model.Issue;
import com.getxiaomi.depagent.model.ModuleDependencyTree;
import com.getxiaomi.depagent.model.ModuleInfo;
import com.getxiaomi.depagent.model.ResolvedDependency;
import com.getxiaomi.depagent.model.ScanResult;

import java.util.HashSet;
import java.util.Set;

/**
 * Heuristically detects "implicit" dependencies: a Java import in source code whose package
 * is plausibly provided only by a transitive (depth &gt; 1) jar, never declared directly.
 *
 * <p>This is best-effort — we don't actually open jars to enumerate package contents (that
 * would require resolving the local Maven repository); instead we use the artifactId as a
 * crude proxy for the package prefix. The rule fires only when the artifactId tokens appear
 * in the import path, which keeps false positives manageable while still catching the
 * canonical cases (jackson-databind, slf4j-api, guava-style packages).
 */
public class ImplicitDepDetector {

    private static final Set<String> JDK_PREFIXES = new HashSet<>();
    static {
        JDK_PREFIXES.add("java");
        JDK_PREFIXES.add("javax");
        JDK_PREFIXES.add("jdk");
        JDK_PREFIXES.add("sun");
    }

    public void detect(ScanResult result) {
        for (ModuleInfo module : result.getModules()) {
            if ("pom".equalsIgnoreCase(module.getPackaging())) continue;
            ModuleDependencyTree tree = result.getTrees().get(module.getArtifactId());
            if (tree == null) continue;

            Set<String> directGAs = new HashSet<>();
            for (DeclaredDependency d : module.getDeclaredDependencies()) directGAs.add(d.ga());

            for (String pkg : module.getSourceImports()) {
                if (pkg == null || pkg.isEmpty()) continue;
                String top = pkg.split("\\.")[0];
                if (JDK_PREFIXES.contains(top)) continue;
                if (pkg.startsWith(module.getGroupId() == null ? "###" : module.getGroupId())) continue;

                ResolvedDependency provider = guessProvider(pkg, tree);
                if (provider == null) continue;
                if (provider.getDepth() <= 1) continue; // Provided directly — fine.
                if (directGAs.contains(provider.ga())) continue;

                Issue issue = new Issue(
                        Issue.Kind.IMPLICIT,
                        Issue.Severity.LOW,
                        module.getArtifactId(),
                        provider.ga(),
                        "隐式依赖：源码 import " + pkg + "，但 " + provider.ga() +
                                " 仅作为传递依赖（depth=" + provider.getDepth() + "）被引入")
                        .with("import_package", pkg)
                        .with("provider_gav", provider.gav())
                        .with("depth", String.valueOf(provider.getDepth()));
                result.getIssues().add(issue);
            }
        }
    }

    /** Crude heuristic: artifactId tokens appearing in the imported package. */
    private ResolvedDependency guessProvider(String pkg, ModuleDependencyTree tree) {
        ResolvedDependency best = null;
        int bestScore = 0;
        for (ResolvedDependency r : tree.getResolved()) {
            int score = score(pkg, r);
            if (score > bestScore) {
                bestScore = score;
                best = r;
            }
        }
        return bestScore >= 2 ? best : null;
    }

    private int score(String pkg, ResolvedDependency r) {
        String lowerPkg = pkg.toLowerCase();
        String[] tokens = r.getArtifactId().toLowerCase().split("[-_.]");
        int score = 0;
        for (String t : tokens) {
            if (t.length() < 2) continue;
            if (lowerPkg.contains(t)) score++;
        }
        // Group id signal: if pkg starts with groupId, that's a strong hit.
        if (r.getGroupId() != null && lowerPkg.startsWith(r.getGroupId().toLowerCase())) score += 2;
        return score;
    }
}
