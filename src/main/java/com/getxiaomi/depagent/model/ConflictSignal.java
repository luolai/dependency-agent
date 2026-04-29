package com.getxiaomi.depagent.model;

/** A conflict marker emitted by `mvn dependency:tree -Dverbose=true`. */
public class ConflictSignal {
    private final String groupId;
    private final String artifactId;
    private final String omittedVersion;
    private final String winningVersion;
    private final String reason;

    public ConflictSignal(String groupId, String artifactId, String omittedVersion,
                          String winningVersion, String reason) {
        this.groupId = groupId;
        this.artifactId = artifactId;
        this.omittedVersion = omittedVersion;
        this.winningVersion = winningVersion;
        this.reason = reason;
    }

    public String getGroupId() { return groupId; }
    public String getArtifactId() { return artifactId; }
    public String getOmittedVersion() { return omittedVersion; }
    public String getWinningVersion() { return winningVersion; }
    public String getReason() { return reason; }

    public String ga() { return groupId + ":" + artifactId; }
}
