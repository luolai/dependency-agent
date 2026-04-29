package com.getxiaomi.depagent.analyzer;

import com.getxiaomi.depagent.model.ConflictSignal;
import com.getxiaomi.depagent.model.ModuleDependencyTree;
import com.getxiaomi.depagent.model.ResolvedDependency;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Invokes `mvn dependency:tree -Dverbose=true` on the project root and parses its output
 * into per-module {@link ModuleDependencyTree} structures.
 */
public class DependencyTreeBuilder {

    private static final Logger log = LoggerFactory.getLogger(DependencyTreeBuilder.class);

    /** Detects the per-module banner that mvn prints between modules. */
    private static final Pattern MODULE_BANNER = Pattern.compile(
            "^\\[INFO]\\s+-+<\\s*([^:]+):([^\\s>]+)\\s*>-+");

    /** The line announcing the dependency:tree goal start (also carries module artifactId). */
    private static final Pattern TREE_GOAL = Pattern.compile(
            "^\\[INFO]\\s+---\\s+\\S+:tree\\b.*@\\s+(\\S+)\\s+---");

    /** Tree content line. Strips the [INFO] prefix when present. */
    private static final Pattern INFO_PREFIX = Pattern.compile("^\\[INFO](?:\\s|$)");

    public Map<String, ModuleDependencyTree> buildAll(Path projectRoot, String mvnExecutable) throws IOException {
        List<String> command = new ArrayList<>();
        command.add(mvnExecutable);
        command.add("-B");
        command.add("dependency:tree");
        command.add("-Dverbose=true");

        log.info("Running: {} (cwd={})", String.join(" ", command), projectRoot);
        ProcessBuilder pb = new ProcessBuilder(command)
                .directory(projectRoot.toFile())
                .redirectErrorStream(true);
        Process p = pb.start();

        Map<String, ModuleDependencyTree> result = new LinkedHashMap<>();
        String currentModuleArtifactId = null;
        ModuleDependencyTree currentTree = null;
        boolean insideTree = false;

        try (BufferedReader br = new BufferedReader(
                new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
            String raw;
            while ((raw = br.readLine()) != null) {
                Matcher banner = MODULE_BANNER.matcher(raw);
                if (banner.find()) {
                    currentModuleArtifactId = banner.group(2);
                    insideTree = false;
                    continue;
                }
                Matcher goal = TREE_GOAL.matcher(raw);
                if (goal.find()) {
                    String artifactId = goal.group(1);
                    if (currentModuleArtifactId == null) currentModuleArtifactId = artifactId;
                    currentTree = result.computeIfAbsent(currentModuleArtifactId, ModuleDependencyTree::new);
                    insideTree = true;
                    continue;
                }
                if (!insideTree || currentTree == null) continue;

                String stripped = INFO_PREFIX.matcher(raw).replaceFirst("");
                if (stripped.startsWith("[")) {
                    // Other Maven log lines (e.g. [WARNING]) — end of tree section heuristically.
                    insideTree = false;
                    continue;
                }
                if (stripped.trim().isEmpty()) continue;
                if (stripped.startsWith("BUILD ") || stripped.startsWith("Total time")) continue;

                parseTreeLine(stripped, currentTree);
            }
        }

        try {
            int exit = p.waitFor();
            if (exit != 0) {
                log.warn("mvn dependency:tree exited with code {}", exit);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return result;
    }

    /** Parses one tree line and appends to the current module's tree. */
    static void parseTreeLine(String line, ModuleDependencyTree tree) {
        // Locate the connector marker which determines depth.
        // Connectors: "+- ", "\- ". Indent prefixes: "|  " or "   ", each 3 chars.
        int idx;
        if ((idx = line.indexOf("+- ")) >= 0 || (idx = line.indexOf("\\- ")) >= 0) {
            int depth = idx / 3 + 1;
            String content = line.substring(idx + 3).trim();
            ParsedNode parsed = parseNode(content);
            if (parsed == null) return;
            if (parsed.conflict != null) {
                tree.getConflicts().add(parsed.conflict);
            } else {
                tree.getResolved().add(new ResolvedDependency(
                        parsed.groupId, parsed.artifactId, parsed.type, parsed.classifier,
                        parsed.version, parsed.scope, depth));
            }
        } else {
            // The root line of the module's tree: "groupId:artifactId:type:version" (no connector).
            String content = line.trim();
            if (content.isEmpty()) return;
            ParsedNode parsed = parseNode(content);
            if (parsed != null && parsed.conflict == null) {
                tree.getResolved().add(new ResolvedDependency(
                        parsed.groupId, parsed.artifactId, parsed.type, parsed.classifier,
                        parsed.version, parsed.scope, 0));
            }
        }
    }

    private static class ParsedNode {
        String groupId, artifactId, type, classifier, version, scope;
        ConflictSignal conflict;
    }

    private static int firstNonNeg(int... values) {
        int best = -1;
        for (int v : values) {
            if (v < 0) continue;
            if (best < 0 || v < best) best = v;
        }
        return best;
    }

    /** Parses a single coordinate line, possibly wrapped as "(... - omitted for conflict with X)". */
    static ParsedNode parseNode(String content) {
        boolean wrapped = content.startsWith("(") && content.endsWith(")");
        String reason = null;
        String winning = null;
        if (wrapped) {
            String inner = content.substring(1, content.length() - 1);
            // Annotations may chain: "version managed from 2.13.0; omitted for duplicate".
            String tail = inner.toLowerCase(Locale.ROOT);
            int conflictAt = tail.indexOf("omitted for conflict with");
            int dupAt      = tail.indexOf("omitted for duplicate");
            int cycleAt    = tail.indexOf("omitted for cycle");
            int managedAt  = tail.indexOf("version managed from");
            if (conflictAt >= 0) {
                reason = "conflict";
                String afterPhrase = inner.substring(conflictAt + "omitted for conflict with".length()).trim();
                int end = afterPhrase.indexOf(';');
                if (end < 0) end = afterPhrase.length();
                winning = afterPhrase.substring(0, end).trim();
            } else if (dupAt >= 0) {
                reason = "duplicate";
            } else if (cycleAt >= 0) {
                reason = "cycle";
            } else if (managedAt >= 0) {
                reason = "managed";
            }
            int firstAnno = firstNonNeg(conflictAt, dupAt, cycleAt, managedAt);
            int dash = (firstAnno > 0) ? inner.lastIndexOf(" - ", firstAnno) : -1;
            if (dash > 0) {
                inner = inner.substring(0, dash).trim();
            } else if (firstAnno > 0) {
                inner = inner.substring(0, firstAnno).trim();
                if (inner.endsWith(";") || inner.endsWith("-")) inner = inner.substring(0, inner.length() - 1).trim();
            }
            content = inner;
        } else {
            // Non-wrapped lines may carry trailing annotations like "(version managed from X)".
            int paren = content.indexOf(" (");
            if (paren > 0) content = content.substring(0, paren).trim();
        }
        String[] parts = content.split(":");
        // Expected forms:
        //   g:a:type:version              (4)
        //   g:a:type:version:scope        (5)
        //   g:a:type:classifier:version:scope (6)
        if (parts.length < 4) return null;
        ParsedNode n = new ParsedNode();
        n.groupId = parts[0];
        n.artifactId = parts[1];
        n.type = parts[2];
        if (parts.length == 4) {
            n.version = parts[3];
        } else if (parts.length == 5) {
            n.version = parts[3];
            n.scope = parts[4];
        } else {
            n.classifier = parts[3];
            n.version = parts[4];
            n.scope = parts[5];
        }
        if (reason != null && "conflict".equals(reason)) {
            n.conflict = new ConflictSignal(n.groupId, n.artifactId, n.version, winning, reason);
        } else if (reason != null) {
            // duplicate / cycle / managed — not surfaced as conflicts but skip resolved record.
            n.conflict = new ConflictSignal(n.groupId, n.artifactId, n.version, n.version, reason);
        }
        return n;
    }
}
