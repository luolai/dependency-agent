package com.getxiaomi.depagent.model;

import java.util.Objects;

/** A &lt;dependency&gt; entry as written in a pom (raw, before resolution). */
public class DeclaredDependency {
    private final String groupId;
    private final String artifactId;
    /** Raw version string from pom, may be null (managed) or contain ${...} expressions. */
    private final String version;
    private final String scope;
    private final String type;
    /** True if version was explicitly written in the dependency element (vs. inherited from management). */
    private final boolean versionExplicit;

    public DeclaredDependency(String groupId, String artifactId, String version,
                              String scope, String type, boolean versionExplicit) {
        this.groupId = groupId;
        this.artifactId = artifactId;
        this.version = version;
        this.scope = scope;
        this.type = type;
        this.versionExplicit = versionExplicit;
    }

    public String getGroupId() { return groupId; }
    public String getArtifactId() { return artifactId; }
    public String getVersion() { return version; }
    public String getScope() { return scope; }
    public String getType() { return type; }
    public boolean isVersionExplicit() { return versionExplicit; }

    public String ga() { return groupId + ":" + artifactId; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof DeclaredDependency)) return false;
        DeclaredDependency that = (DeclaredDependency) o;
        return Objects.equals(groupId, that.groupId)
                && Objects.equals(artifactId, that.artifactId)
                && Objects.equals(version, that.version);
    }

    @Override
    public int hashCode() { return Objects.hash(groupId, artifactId, version); }
}
