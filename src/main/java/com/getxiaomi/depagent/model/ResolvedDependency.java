package com.getxiaomi.depagent.model;

/** A dependency that survives Maven resolution for a module (the version actually loaded). */
public class ResolvedDependency {
    private final String groupId;
    private final String artifactId;
    private final String type;
    private final String classifier;
    private final String version;
    private final String scope;
    private final int depth;

    public ResolvedDependency(String groupId, String artifactId, String type, String classifier,
                              String version, String scope, int depth) {
        this.groupId = groupId;
        this.artifactId = artifactId;
        this.type = type;
        this.classifier = classifier;
        this.version = version;
        this.scope = scope;
        this.depth = depth;
    }

    public String getGroupId() { return groupId; }
    public String getArtifactId() { return artifactId; }
    public String getType() { return type; }
    public String getClassifier() { return classifier; }
    public String getVersion() { return version; }
    public String getScope() { return scope; }
    public int getDepth() { return depth; }

    public String ga() { return groupId + ":" + artifactId; }
    public String gav() { return groupId + ":" + artifactId + ":" + version; }
}
