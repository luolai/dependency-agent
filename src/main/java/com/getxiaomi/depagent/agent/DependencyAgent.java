package com.getxiaomi.depagent.agent;

import com.getxiaomi.depagent.analyzer.ConflictDetector;
import com.getxiaomi.depagent.analyzer.DependencyTreeBuilder;
import com.getxiaomi.depagent.analyzer.ImplicitDepDetector;
import com.getxiaomi.depagent.analyzer.OverrideDetector;
import com.getxiaomi.depagent.config.AgentConfig;
import com.getxiaomi.depagent.llm.LlmClient;
import com.getxiaomi.depagent.llm.LlmFactory;
import com.getxiaomi.depagent.model.ModuleDependencyTree;
import com.getxiaomi.depagent.model.ModuleInfo;
import com.getxiaomi.depagent.model.ScanResult;
import com.getxiaomi.depagent.report.MarkdownReporter;
import com.getxiaomi.depagent.scanner.PomScanner;
import com.getxiaomi.depagent.scanner.SourceImportScanner;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Map;

/** Orchestrates the full scan pipeline: scan → resolve → detect → LLM → report. */
public class DependencyAgent {

    private static final Logger log = LoggerFactory.getLogger(DependencyAgent.class);

    private final Path projectRoot;
    private final AgentConfig llmConfig;
    private final String mvnExecutable;
    private final boolean skipLlm;

    public DependencyAgent(Path projectRoot, AgentConfig llmConfig, String mvnExecutable, boolean skipLlm) {
        this.projectRoot = projectRoot;
        this.llmConfig = llmConfig;
        this.mvnExecutable = mvnExecutable;
        this.skipLlm = skipLlm;
    }

    public ScanResult run(Path reportPath) throws IOException {
        ScanResult result = new ScanResult(projectRoot);

        log.info("[1/5] Scanning pom.xml files under {}", projectRoot);
        PomScanner pomScanner = new PomScanner();
        result.getModules().addAll(pomScanner.scan(projectRoot));
        log.info("Discovered {} module(s)", result.getModules().size());

        log.info("[2/5] Scanning Java sources for imports");
        SourceImportScanner sourceScanner = new SourceImportScanner();
        for (ModuleInfo m : result.getModules()) {
            if ("pom".equalsIgnoreCase(m.getPackaging())) continue;
            m.getSourceImports().addAll(sourceScanner.scanModule(m.getPomPath().getParent()));
        }

        log.info("[3/5] Building dependency tree via mvn");
        DependencyTreeBuilder treeBuilder = new DependencyTreeBuilder();
        Map<String, ModuleDependencyTree> trees = treeBuilder.buildAll(projectRoot, mvnExecutable);
        result.getTrees().putAll(trees);
        log.info("Captured trees for {} module(s)", trees.size());

        log.info("[4/5] Running rule-based detectors");
        new OverrideDetector().detect(result);
        new ConflictDetector().detect(result);
        new ImplicitDepDetector().detect(result);
        log.info("Found {} issue(s) total", result.getIssues().size());

        String llmAnalysis = null;
        String llmMeta = null;
        if (!skipLlm && llmConfig != null && !result.getIssues().isEmpty()) {
            log.info("[5/5] Asking LLM ({} / {}) for analysis", llmConfig.getProvider(), llmConfig.getModel());
            try {
                LlmClient client = LlmFactory.create(llmConfig);
                llmAnalysis = analyseWithLlm(client, result);
                llmMeta = client.providerName() + " / " + client.modelName();
            } catch (Exception e) {
                log.warn("LLM analysis failed: {}", e.toString());
                llmAnalysis = "> LLM 分析失败：" + e.getMessage();
            }
        } else if (skipLlm) {
            log.info("[5/5] Skipping LLM analysis (--skip-llm)");
        } else if (result.getIssues().isEmpty()) {
            log.info("[5/5] No issues — skipping LLM analysis");
        }

        new MarkdownReporter().write(result, reportPath, llmAnalysis, llmMeta);
        return result;
    }

    private String analyseWithLlm(LlmClient client, ScanResult result) throws IOException {
        String system = "你是一名 Java/Maven 依赖管理专家。基于给定的检测结果，给出可执行的修复建议。" +
                "要求：(1) 按优先级排序；(2) 每条建议指出具体应该改哪个 pom 的哪个位置；" +
                "(3) 给出 why（为什么这么改）；(4) 用 Markdown 输出，控制在 600 字以内。" +
                "(5) 如果有多模块统一管理被破坏的情况，优先建议使用 BOM 或 parent 的 dependencyManagement 收敛。";

        StringBuilder sb = new StringBuilder();
        sb.append("## 项目结构\n");
        for (ModuleInfo m : result.getModules()) {
            sb.append("- ").append(m.getArtifactId())
              .append(" (packaging=").append(m.getPackaging()).append(")\n");
        }
        sb.append("\n## 检测到的问题\n");
        for (com.getxiaomi.depagent.model.Issue issue : result.getIssues()) {
            sb.append("- [").append(issue.getKind()).append("/").append(issue.getSeverity()).append("] ")
              .append("module=").append(issue.getModuleArtifactId())
              .append(", ga=").append(issue.getGa()).append("\n  ")
              .append(issue.getSummary()).append("\n");
            issue.getDetails().forEach((k, v) ->
                    sb.append("    · ").append(k).append("=").append(v).append("\n"));
        }
        sb.append("\n请给出修复建议。");
        return client.complete(system, sb.toString());
    }
}
