package com.getxiaomi.depagent.analyzer;

import com.getxiaomi.depagent.model.DeclaredDependency;
import com.getxiaomi.depagent.model.Issue;
import com.getxiaomi.depagent.model.ModuleDependencyTree;
import com.getxiaomi.depagent.model.ModuleInfo;
import com.getxiaomi.depagent.model.ResolvedDependency;
import com.getxiaomi.depagent.model.ScanResult;

import java.util.HashMap;
import java.util.Map;

/**
 * Detects modules that break the project's unified dependency management.
 *
 * <p>Two signals:
 * <ol>
 *   <li>A child module declares an explicit {@code <version>} on a dependency that is already
 *       managed by an aggregator pom or imported BOM in the same project. The explicit
 *       version overrides the unified one.</li>
 *   <li>The resolved version observed in the dependency tree differs from the version
 *       declared by any aggregator pom's {@code <dependencyManagement>} for the same GA.</li>
 * </ol>
 */
public class OverrideDetector {

    public void detect(ScanResult result) {
        Map<String, AggregatorPin> managed = collectAggregatorPins(result);

        for (ModuleInfo module : result.getModules()) {
            if ("pom".equalsIgnoreCase(module.getPackaging())) continue;

            for (DeclaredDependency dep : module.getDeclaredDependencies()) {
                if (!dep.isVersionExplicit()) continue;
                AggregatorPin pin = managed.get(dep.ga());
                if (pin == null) continue;
                if (sameModule(pin, module)) continue;

                String declared = dep.getVersion();
                if (declared == null || declared.contains("${")) continue;
                if (declared.equals(pin.version)) continue;

                Issue issue = new Issue(
                        Issue.Kind.OVERRIDE,
                        Issue.Severity.HIGH,
                        module.getArtifactId(),
                        dep.ga(),
                        "覆盖统一管理：模块 " + module.getArtifactId() + " 显式指定 " +
                                dep.ga() + ":" + declared + "，与 " + pin.sourceArtifactId +
                                " 中统一管理的版本 " + pin.version + " 不一致")
                        .with("declared_version", declared)
                        .with("managed_version", pin.version)
                        .with("managed_in", pin.sourceArtifactId);
                result.getIssues().add(issue);
            }
        }

        // Also surface mismatches between resolved version and managed version.
        for (Map.Entry<String, ModuleDependencyTree> e : result.getTrees().entrySet()) {
            String moduleId = e.getKey();
            for (ResolvedDependency r : e.getValue().getResolved()) {
                AggregatorPin pin = managed.get(r.ga());
                if (pin == null) continue;
                if (r.getVersion() == null || r.getVersion().equals(pin.version)) continue;

                boolean alreadyReported = result.getIssues().stream().anyMatch(i ->
                        i.getKind() == Issue.Kind.OVERRIDE
                                && i.getModuleArtifactId().equals(moduleId)
                                && i.getGa().equals(r.ga()));
                if (alreadyReported) continue;

                Issue issue = new Issue(
                        Issue.Kind.OVERRIDE,
                        Issue.Severity.MEDIUM,
                        moduleId,
                        r.ga(),
                        "实际生效版本与统一管理不符：模块 " + moduleId + " 解析出 " +
                                r.gav() + "，但 " + pin.sourceArtifactId +
                                " 中统一管理为 " + pin.version)
                        .with("resolved_version", r.getVersion())
                        .with("managed_version", pin.version)
                        .with("managed_in", pin.sourceArtifactId);
                result.getIssues().add(issue);
            }
        }
    }

    /** Collect dependencyManagement entries declared by aggregator (packaging=pom) modules. */
    private Map<String, AggregatorPin> collectAggregatorPins(ScanResult result) {
        Map<String, AggregatorPin> map = new HashMap<>();
        for (ModuleInfo m : result.getModules()) {
            if (!"pom".equalsIgnoreCase(m.getPackaging())) continue;
            for (DeclaredDependency d : m.getManagedDependencies()) {
                if (d.getVersion() == null || d.getVersion().contains("${")) continue;
                map.putIfAbsent(d.ga(), new AggregatorPin(m.getArtifactId(), d.getVersion()));
            }
        }
        return map;
    }

    private boolean sameModule(AggregatorPin pin, ModuleInfo module) {
        return pin.sourceArtifactId.equals(module.getArtifactId());
    }

    private static class AggregatorPin {
        final String sourceArtifactId;
        final String version;
        AggregatorPin(String sourceArtifactId, String version) {
            this.sourceArtifactId = sourceArtifactId;
            this.version = version;
        }
    }
}
