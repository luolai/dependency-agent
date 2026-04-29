package com.getxiaomi.depagent.llm;

import com.getxiaomi.depagent.config.AgentConfig;

/**
 * Xiaomi MiMo Open Platform — OpenAI-compatible chat completions endpoint.
 *
 * <p>Default base URL: {@code https://api.xiaomimimo.com}. Authentication uses an
 * {@code Authorization: Bearer <api_key>} header just like OpenAI. Set the {@code model}
 * field in {@code agent.yml} to whichever MiMo model you have access to (e.g.
 * {@code mimo-pro}).
 *
 * <p>Reference: https://platform.xiaomimimo.com/#/docs/welcome
 */
public class MiMoProvider extends OpenAIProvider {
    public MiMoProvider(AgentConfig cfg) {
        super(cfg, "mimo", "https://api.xiaomimimo.com/v1");
    }
}
