package com.getxiaomi.depagent.cli;

import com.getxiaomi.depagent.agent.DependencyAgent;
import com.getxiaomi.depagent.config.AgentConfig;
import com.getxiaomi.depagent.config.ConfigLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import picocli.CommandLine;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.concurrent.Callable;

@CommandLine.Command(
        name = "scan",
        description = "Scan a Maven project and generate a dependency analysis report")
public class ScanCommand implements Callable<Integer> {

    private static final Logger log = LoggerFactory.getLogger(ScanCommand.class);

    @CommandLine.Parameters(index = "0",
            description = "Path to the Maven project root (must contain a pom.xml)")
    private Path projectPath;

    @CommandLine.Option(names = {"-c", "--config"},
            description = "Path to agent.yml (default: ./config/agent.yml)")
    private Path configPath = Paths.get("config", "agent.yml");

    @CommandLine.Option(names = {"-r", "--report"},
            description = "Output Markdown report path (default: ./dependency-report.md)")
    private Path reportPath = Paths.get("dependency-report.md");

    @CommandLine.Option(names = {"--skip-llm"},
            description = "Skip LLM analysis, only run rule-based detection")
    private boolean skipLlm;

    @CommandLine.Option(names = {"--mvn"},
            description = "Path to mvn executable (default: 'mvn' on PATH)")
    private String mvnExecutable = "mvn";

    @Override
    public Integer call() throws Exception {
        if (!Files.isDirectory(projectPath)) {
            log.error("Not a directory: {}", projectPath);
            return 2;
        }
        if (!Files.isRegularFile(projectPath.resolve("pom.xml"))) {
            log.error("No pom.xml found at: {}", projectPath);
            return 2;
        }

        AgentConfig config = null;
        if (!skipLlm) {
            if (!Files.isRegularFile(configPath)) {
                log.error("LLM config not found at {}. Pass --skip-llm to run rules only, or copy config/agent.yml.example to {}.",
                        configPath, configPath);
                return 2;
            }
            config = ConfigLoader.load(configPath);
        }

        DependencyAgent agent = new DependencyAgent(projectPath, config, mvnExecutable, skipLlm);
        agent.run(reportPath);
        log.info("Report written to {}", reportPath.toAbsolutePath());
        return 0;
    }
}
