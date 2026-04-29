package com.getxiaomi.depagent.llm;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.getxiaomi.depagent.config.AgentConfig;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;

import java.io.IOException;
import java.time.Duration;

/**
 * OpenAI Chat Completions API. Also covers any vendor that exposes a compatible /chat/completions
 * endpoint (Moonshot, DashScope compatible-mode, Together, etc.) via the {@code base_url} option.
 */
public class OpenAIProvider implements LlmClient {

    private static final MediaType JSON = MediaType.get("application/json; charset=utf-8");
    private static final ObjectMapper M = new ObjectMapper();

    private final AgentConfig cfg;
    private final OkHttpClient http;
    private final String endpoint;
    private final String providerLabel;

    public OpenAIProvider(AgentConfig cfg) { this(cfg, "openai", "https://api.openai.com/v1"); }

    OpenAIProvider(AgentConfig cfg, String providerLabel, String defaultBase) {
        this.cfg = cfg;
        this.providerLabel = providerLabel;
        String base = (cfg.getBaseUrl() == null || cfg.getBaseUrl().isEmpty()) ? defaultBase : trimSlash(cfg.getBaseUrl());
        this.endpoint = base + "/chat/completions";
        this.http = new OkHttpClient.Builder()
                .callTimeout(Duration.ofSeconds(cfg.getTimeoutSeconds()))
                .build();
    }

    @Override
    public String complete(String systemPrompt, String userPrompt) throws IOException {
        ObjectNode body = M.createObjectNode();
        body.put("model", cfg.getModel());
        body.put("temperature", cfg.getTemperature());
        body.put("max_tokens", cfg.getMaxTokens());
        ArrayNode messages = body.putArray("messages");
        if (systemPrompt != null && !systemPrompt.isEmpty()) {
            ObjectNode sys = messages.addObject();
            sys.put("role", "system");
            sys.put("content", systemPrompt);
        }
        ObjectNode usr = messages.addObject();
        usr.put("role", "user");
        usr.put("content", userPrompt);

        Request req = new Request.Builder()
                .url(endpoint)
                .header("Authorization", "Bearer " + nullSafe(cfg.getApiKey()))
                .header("Content-Type", "application/json")
                .post(RequestBody.create(M.writeValueAsBytes(body), JSON))
                .build();

        try (Response resp = http.newCall(req).execute()) {
            String text = bodyString(resp.body());
            if (!resp.isSuccessful()) {
                throw new IOException(providerLabel + " request failed (" + resp.code() + "): " + text);
            }
            JsonNode root = M.readTree(text);
            JsonNode choice = root.path("choices").path(0).path("message").path("content");
            return choice.isMissingNode() ? "" : choice.asText();
        }
    }

    @Override public String providerName() { return providerLabel; }
    @Override public String modelName() { return cfg.getModel(); }

    private static String trimSlash(String s) {
        return s.endsWith("/") ? s.substring(0, s.length() - 1) : s;
    }
    private static String nullSafe(String s) { return s == null ? "" : s; }
    private static String bodyString(ResponseBody body) throws IOException {
        return body == null ? "" : body.string();
    }
}
