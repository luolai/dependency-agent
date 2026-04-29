package com.getxiaomi.depagent.llm;

import java.io.IOException;

/** Minimal completion interface used by the agent. */
public interface LlmClient {
    /** Single-turn completion. Returns the assistant's reply text. */
    String complete(String systemPrompt, String userPrompt) throws IOException;

    /** Provider id for logging / report metadata. */
    String providerName();

    /** Resolved model id. */
    String modelName();
}
