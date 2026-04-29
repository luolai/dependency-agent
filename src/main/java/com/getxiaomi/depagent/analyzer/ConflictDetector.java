package com.getxiaomi.depagent.analyzer;

import com.getxiaomi.depagent.model.ConflictSignal;
import com.getxiaomi.depagent.model.Issue;
import com.getxiaomi.depagent.model.ModuleDependencyTree;
import com.getxiaomi.depagent.model.ResolvedDependency;
import com.getxiaomi.depagent.model.ScanResult;

import java.util.HashSet;
import java.util.Set;

/**
 * Surfaces version conflicts: same {@code groupId:artifactId} appears with multiple
 * versions in a module's verbose tree, and Maven had to pick one via nearest-wins.
 */
public class ConflictDetector {

    public void detect(ScanResult result) {
        for (ModuleDependencyTree tree : result.getTrees().values()) {
            Set<String> reported = new HashSet<>();
            for (ConflictSignal signal : tree.getConflicts()) {
                if (!"conflict".equals(signal.getReason())) continue;
                String key = signal.ga() + "|" + signal.getOmittedVersion();
                if (!reported.add(key)) continue;

                String winning = signal.getWinningVersion();
                if (winning == null || winning.isEmpty()) {
                    winning = findResolvedVersion(tree, signal.ga());
                }
                Issue issue = new Issue(
                        Issue.Kind.CONFLICT,
                        Issue.Severity.MEDIUM,
                        tree.getModuleArtifactId(),
                        signal.ga(),
                        "依赖冲突：" + signal.ga() + " 存在多个版本，" +
                                signal.getOmittedVersion() + " 被仲裁掉，" +
                                "最终生效 " + (winning == null ? "(未识别)" : winning))
                        .with("omitted", signal.getOmittedVersion())
                        .with("winning", winning == null ? "?" : winning);
                result.getIssues().add(issue);
            }
        }
    }

    private String findResolvedVersion(ModuleDependencyTree tree, String ga) {
        for (ResolvedDependency r : tree.getResolved()) {
            if (r.ga().equals(ga)) return r.getVersion();
        }
        return null;
    }
}
