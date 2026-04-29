package com.getxiaomi.depagent.report;

import com.getxiaomi.depagent.model.Issue;
import com.getxiaomi.depagent.model.ModuleDependencyTree;
import com.getxiaomi.depagent.model.ModuleInfo;
import com.getxiaomi.depagent.model.ScanResult;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class MarkdownReporter {

    public void write(ScanResult result, Path reportPath, String llmAnalysis, String llmMeta) throws IOException {
        StringBuilder sb = new StringBuilder();
        sb.append("# Maven 依赖分析报告\n\n");
        sb.append("- 项目根目录：`").append(result.getProjectRoot().toAbsolutePath()).append("`\n");
        sb.append("- 生成时间：").append(LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)).append("\n");
        sb.append("- 模块数：").append(result.getModules().size()).append("\n");
        sb.append("- 问题数：").append(result.getIssues().size()).append("\n");
        if (llmMeta != null) sb.append("- LLM：").append(llmMeta).append("\n");
        sb.append("\n");

        appendModuleSection(sb, result);
        appendIssuesSection(sb, result);
        appendTreeSummarySection(sb, result);

        if (llmAnalysis != null && !llmAnalysis.isEmpty()) {
            sb.append("## LLM 智能分析与修复建议\n\n");
            sb.append(llmAnalysis).append("\n");
        }

        Files.write(reportPath, sb.toString().getBytes(StandardCharsets.UTF_8));
    }

    private void appendModuleSection(StringBuilder sb, ScanResult result) {
        sb.append("## 模块概览\n\n");
        sb.append("| ArtifactId | Packaging | 直接依赖 | 管理依赖 | 源码 import 包 |\n");
        sb.append("|---|---|---:|---:|---:|\n");
        for (ModuleInfo m : result.getModules()) {
            sb.append("| ").append(m.getArtifactId())
              .append(" | ").append(m.getPackaging())
              .append(" | ").append(m.getDeclaredDependencies().size())
              .append(" | ").append(m.getManagedDependencies().size())
              .append(" | ").append(m.getSourceImports().size())
              .append(" |\n");
        }
        sb.append("\n");
    }

    private void appendIssuesSection(StringBuilder sb, ScanResult result) {
        Map<Issue.Kind, List<Issue>> byKind = result.getIssues().stream()
                .sorted(Comparator.comparing(Issue::getSeverity).reversed())
                .collect(Collectors.groupingBy(Issue::getKind));

        sb.append("## 检测结果\n\n");
        if (result.getIssues().isEmpty()) {
            sb.append("> 未发现问题。\n\n");
            return;
        }
        appendKind(sb, byKind, Issue.Kind.OVERRIDE, "统一管理被破坏（高优）");
        appendKind(sb, byKind, Issue.Kind.CONFLICT, "依赖版本冲突");
        appendKind(sb, byKind, Issue.Kind.IMPLICIT, "隐式（传递）依赖");
    }

    private void appendKind(StringBuilder sb, Map<Issue.Kind, List<Issue>> byKind,
                            Issue.Kind kind, String title) {
        List<Issue> list = byKind.get(kind);
        if (list == null || list.isEmpty()) return;
        sb.append("### ").append(title).append("（共 ").append(list.size()).append(" 项）\n\n");
        for (Issue issue : list) {
            sb.append("- **[").append(issue.getSeverity()).append("] ")
              .append(issue.getGa()).append("** @ `").append(issue.getModuleArtifactId()).append("`  \n");
            sb.append("  ").append(issue.getSummary()).append("\n");
            issue.getDetails().forEach((k, v) ->
                    sb.append("    - ").append(k).append(": `").append(v).append("`\n"));
        }
        sb.append("\n");
    }

    private void appendTreeSummarySection(StringBuilder sb, ScanResult result) {
        sb.append("## 依赖树摘要（按模块）\n\n");
        for (Map.Entry<String, ModuleDependencyTree> e : result.getTrees().entrySet()) {
            ModuleDependencyTree tree = e.getValue();
            sb.append("### `").append(e.getKey()).append("`\n\n");
            sb.append("- 解析后依赖项数：").append(tree.getResolved().size()).append("\n");
            sb.append("- 冲突信号数：").append(tree.getConflicts().size()).append("\n\n");
        }
    }
}
