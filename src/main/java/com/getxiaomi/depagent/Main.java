package com.getxiaomi.depagent;

import com.getxiaomi.depagent.cli.ScanCommand;
import picocli.CommandLine;

public final class Main {
    public static void main(String[] args) {
        int exit = new CommandLine(new RootCommand())
                .addSubcommand("scan", new ScanCommand())
                .setCaseInsensitiveEnumValuesAllowed(true)
                .execute(args);
        System.exit(exit);
    }

    @CommandLine.Command(
            name = "dependency-agent",
            mixinStandardHelpOptions = true,
            version = "dependency-agent 0.1.0",
            description = "LLM-powered Maven dependency analysis agent")
    static class RootCommand implements Runnable {
        @Override
        public void run() {
            CommandLine.usage(this, System.out);
        }
    }
}
