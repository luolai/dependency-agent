package com.getxiaomi.depagent.model;

import java.util.ArrayList;
import java.util.List;

/** Resolved dependency information for a single module after Maven resolution. */
public class ModuleDependencyTree {
    private final String moduleArtifactId;
    private final List<ResolvedDependency> resolved = new ArrayList<>();
    private final List<ConflictSignal> conflicts = new ArrayList<>();

    public ModuleDependencyTree(String moduleArtifactId) {
        this.moduleArtifactId = moduleArtifactId;
    }

    public String getModuleArtifactId() { return moduleArtifactId; }
    public List<ResolvedDependency> getResolved() { return resolved; }
    public List<ConflictSignal> getConflicts() { return conflicts; }
}
