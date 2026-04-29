package com.getxiaomi.depagent.llm;

import com.getxiaomi.depagent.config.AgentConfig;

/** DeepSeek exposes an OpenAI-compatible chat completions API. */
public class DeepSeekProvider extends OpenAIProvider {
    public DeepSeekProvider(AgentConfig cfg) {
        super(cfg, "deepseek", "https://api.deepseek.com");
    }
}
