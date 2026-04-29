package com.getxiaomi.depagent.scanner;

import com.getxiaomi.depagent.model.DeclaredDependency;
import com.getxiaomi.depagent.model.ModuleInfo;
import org.apache.maven.model.Dependency;
import org.apache.maven.model.Model;
import org.apache.maven.model.Parent;
import org.apache.maven.model.io.xpp3.MavenXpp3Reader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Recursively discovers pom.xml files under a project root and parses their raw form. */
public class PomScanner {

    private static final Logger log = LoggerFactory.getLogger(PomScanner.class);
    private static final Pattern PROP_REF = Pattern.compile("\\$\\{([^}]+)}");

    public List<ModuleInfo> scan(Path projectRoot) throws IOException {
        List<Path> pomPaths = new ArrayList<>();
        Files.walkFileTree(projectRoot, new SimpleFileVisitor<Path>() {
            @Override
            public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
                String name = dir.getFileName() == null ? "" : dir.getFileName().toString();
                if (name.equals("target") || name.equals(".git") || name.equals("node_modules")) {
                    return FileVisitResult.SKIP_SUBTREE;
                }
                return FileVisitResult.CONTINUE;
            }
            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                if (file.getFileName().toString().equals("pom.xml")) {
                    pomPaths.add(file);
                }
                return FileVisitResult.CONTINUE;
            }
        });

        // First pass: parse raw models so we know every module's properties.
        List<RawModule> raws = new ArrayList<>();
        Map<String, Properties> propsByArtifactId = new HashMap<>();
        for (Path pom : pomPaths) {
            try {
                Model model;
                try (InputStream in = Files.newInputStream(pom)) {
                    model = new MavenXpp3Reader().read(in);
                }
                raws.add(new RawModule(pom, model));
                if (model.getArtifactId() != null && model.getProperties() != null) {
                    propsByArtifactId.put(model.getArtifactId(), model.getProperties());
                }
            } catch (Exception e) {
                log.warn("Failed to parse {}: {}", pom, e.getMessage());
            }
        }

        // Second pass: build ModuleInfo with property resolution that walks parent chain.
        List<ModuleInfo> modules = new ArrayList<>();
        for (RawModule raw : raws) {
            try {
                Properties resolved = mergedProperties(raw, propsByArtifactId);
                modules.add(toModule(raw, resolved));
            } catch (Exception e) {
                log.warn("Failed to materialise {}: {}", raw.pomPath, e.getMessage());
            }
        }
        return modules;
    }

    /** Merge own properties with the parent chain's properties (own wins over parent). */
    private Properties mergedProperties(RawModule raw, Map<String, Properties> byArtifactId) {
        Properties out = new Properties();
        Parent parent = raw.model.getParent();
        if (parent != null && byArtifactId.containsKey(parent.getArtifactId())) {
            out.putAll(byArtifactId.get(parent.getArtifactId()));
        }
        if (raw.model.getProperties() != null) out.putAll(raw.model.getProperties());

        if (raw.model.getVersion() != null) out.putIfAbsent("project.version", raw.model.getVersion());
        else if (parent != null && parent.getVersion() != null)
            out.putIfAbsent("project.version", parent.getVersion());
        if (raw.model.getGroupId() != null) out.putIfAbsent("project.groupId", raw.model.getGroupId());
        else if (parent != null && parent.getGroupId() != null)
            out.putIfAbsent("project.groupId", parent.getGroupId());
        return out;
    }

    private ModuleInfo toModule(RawModule raw, Properties props) {
        Model model = raw.model;
        String groupId = model.getGroupId();
        String version = model.getVersion();
        Parent parent = model.getParent();
        if (groupId == null && parent != null) groupId = parent.getGroupId();
        if (version == null && parent != null) version = parent.getVersion();

        ModuleInfo info = new ModuleInfo(
                raw.pomPath,
                groupId,
                model.getArtifactId(),
                version,
                model.getPackaging() == null ? "jar" : model.getPackaging());

        for (Dependency d : model.getDependencies()) {
            info.getDeclaredDependencies().add(toDeclared(d, props));
        }
        if (model.getDependencyManagement() != null) {
            for (Dependency d : model.getDependencyManagement().getDependencies()) {
                info.getManagedDependencies().add(toDeclared(d, props));
            }
        }
        return info;
    }

    private DeclaredDependency toDeclared(Dependency d, Properties props) {
        boolean explicit = d.getVersion() != null;
        String resolvedVersion = resolve(d.getVersion(), props);
        return new DeclaredDependency(
                d.getGroupId(),
                d.getArtifactId(),
                resolvedVersion,
                d.getScope(),
                d.getType(),
                explicit);
    }

    /** Recursively replace {@code ${...}} references with property values. */
    static String resolve(String value, Properties props) {
        if (value == null) return null;
        String prev = null;
        String cur = value;
        int budget = 5;
        while (!cur.equals(prev) && budget-- > 0) {
            prev = cur;
            Matcher m = PROP_REF.matcher(cur);
            StringBuffer sb = new StringBuffer();
            while (m.find()) {
                String key = m.group(1);
                String repl = props.getProperty(key);
                m.appendReplacement(sb, Matcher.quoteReplacement(repl == null ? m.group(0) : repl));
            }
            m.appendTail(sb);
            cur = sb.toString();
        }
        return cur;
    }

    private static class RawModule {
        final Path pomPath;
        final Model model;
        RawModule(Path pomPath, Model model) { this.pomPath = pomPath; this.model = model; }
    }

}
