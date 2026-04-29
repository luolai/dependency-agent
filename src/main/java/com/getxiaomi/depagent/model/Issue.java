package com.getxiaomi.depagent.model;

import java.util.LinkedHashMap;
import java.util.Map;

/** A finding produced by a detector. Free-form facts go into {@link #details}. */
public class Issue {
    public enum Kind { CONFLICT, OVERRIDE, IMPLICIT }
    public enum Severity { LOW, MEDIUM, HIGH }

    private final Kind kind;
    private final Severity severity;
    private final String moduleArtifactId;
    private final String ga;
    private final String summary;
    private final Map<String, String> details = new LinkedHashMap<>();

    public Issue(Kind kind, Severity severity, String moduleArtifactId, String ga, String summary) {
        this.kind = kind;
        this.severity = severity;
        this.moduleArtifactId = moduleArtifactId;
        this.ga = ga;
        this.summary = summary;
    }

    public Issue with(String key, String value) {
        details.put(key, value);
        return this;
    }

    public Kind getKind() { return kind; }
    public Severity getSeverity() { return severity; }
    public String getModuleArtifactId() { return moduleArtifactId; }
    public String getGa() { return ga; }
    public String getSummary() { return summary; }
    public Map<String, String> getDetails() { return details; }
}
