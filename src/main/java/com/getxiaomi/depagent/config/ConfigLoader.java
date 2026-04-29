package com.getxiaomi.depagent.config;

import org.yaml.snakeyaml.Yaml;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class ConfigLoader {

    private static final Pattern ENV_REF = Pattern.compile("\\$\\{([A-Z_][A-Z0-9_]*)}");

    private ConfigLoader() {}

    public static AgentConfig load(Path yamlPath) throws IOException {
        try (InputStream in = Files.newInputStream(yamlPath)) {
            Map<String, Object> raw = new Yaml().load(in);
            if (raw == null) {
                throw new IOException("Empty config file: " + yamlPath);
            }
            return fromMap(raw);
        }
    }

    @SuppressWarnings("unchecked")
    static AgentConfig fromMap(Map<String, Object> raw) {
        AgentConfig cfg = new AgentConfig();
        if (raw.get("provider") != null)        cfg.setProvider(resolveEnv(raw.get("provider").toString()));
        if (raw.get("model") != null)           cfg.setModel(resolveEnv(raw.get("model").toString()));
        if (raw.get("api_key") != null)         cfg.setApiKey(resolveEnv(raw.get("api_key").toString()));
        if (raw.get("base_url") != null)        cfg.setBaseUrl(resolveEnv(raw.get("base_url").toString()));
        if (raw.get("max_tokens") != null)      cfg.setMaxTokens(((Number) raw.get("max_tokens")).intValue());
        if (raw.get("temperature") != null)     cfg.setTemperature(((Number) raw.get("temperature")).doubleValue());
        if (raw.get("timeout_seconds") != null) cfg.setTimeoutSeconds(((Number) raw.get("timeout_seconds")).intValue());
        return cfg;
    }

    /** Replace ${VAR} occurrences with environment variable values. Empty when unset. */
    private static String resolveEnv(String value) {
        if (value == null) return null;
        Matcher m = ENV_REF.matcher(value);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            String envVal = System.getenv(m.group(1));
            m.appendReplacement(sb, Matcher.quoteReplacement(envVal == null ? "" : envVal));
        }
        m.appendTail(sb);
        return sb.toString();
    }
}
