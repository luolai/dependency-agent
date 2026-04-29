package com.getxiaomi.depagent.model;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** A discovered Maven module within the scanned project. */
public class ModuleInfo {
    private final Path pomPath;
    private final String groupId;
    private final String artifactId;
    private final String version;
    private final String packaging;
    /** Direct dependencies declared in this module's pom (own version, may be null if managed). */
    private final List<DeclaredDependency> declaredDependencies = new ArrayList<>();
    /** Versions written into <dependencyManagement> by this module itself. */
    private final List<DeclaredDependency> managedDependencies = new ArrayList<>();
    /** Imports observed in this module's source code (top-level package prefixes). */
    private final List<String> sourceImports = new ArrayList<>();

    public ModuleInfo(Path pomPath, String groupId, String artifactId, String version, String packaging) {
        this.pomPath = pomPath;
        this.groupId = groupId;
        this.artifactId = artifactId;
        this.version = version;
        this.packaging = packaging;
    }

    public Path getPomPath() { return pomPath; }
    public String getGroupId() { return groupId; }
    public String getArtifactId() { return artifactId; }
    public String getVersion() { return version; }
    public String getPackaging() { return packaging; }
    public List<DeclaredDependency> getDeclaredDependencies() { return declaredDependencies; }
    public List<DeclaredDependency> getManagedDependencies() { return managedDependencies; }
    public List<String> getSourceImports() { return sourceImports; }

    public String coordinate() {
        return groupId + ":" + artifactId + ":" + version;
    }
}
