package com.getxiaomi.depagent.llm;

import com.getxiaomi.depagent.config.AgentConfig;

import java.util.Locale;

public final class LlmFactory {
    private LlmFactory() {}

    public static LlmClient create(AgentConfig cfg) {
        String provider = cfg.getProvider() == null ? "mimo" : cfg.getProvider().toLowerCase(Locale.ROOT);
        switch (provider) {
            case "mimo":      return new MiMoProvider(cfg);
            case "anthropic": return new AnthropicProvider(cfg);
            case "openai":    return new OpenAIProvider(cfg);
            case "deepseek":  return new DeepSeekProvider(cfg);
            case "ollama":    return new OllamaProvider(cfg);
            default: throw new IllegalArgumentException("Unknown LLM provider: " + provider);
        }
    }
}
