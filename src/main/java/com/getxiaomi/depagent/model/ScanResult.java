package com.getxiaomi.depagent.model;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Aggregates everything we observed about the scanned project. */
public class ScanResult {
    private final Path projectRoot;
    private final List<ModuleInfo> modules = new ArrayList<>();
    private final Map<String, ModuleDependencyTree> trees = new LinkedHashMap<>();
    private final List<Issue> issues = new ArrayList<>();

    public ScanResult(Path projectRoot) { this.projectRoot = projectRoot; }

    public Path getProjectRoot() { return projectRoot; }
    public List<ModuleInfo> getModules() { return modules; }
    public Map<String, ModuleDependencyTree> getTrees() { return trees; }
    public List<Issue> getIssues() { return issues; }
}
