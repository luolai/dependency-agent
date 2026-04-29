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

public class AnthropicProvider implements LlmClient {

    private static final MediaType JSON = MediaType.get("application/json; charset=utf-8");
    private static final ObjectMapper M = new ObjectMapper();

    private final AgentConfig cfg;
    private final OkHttpClient http;
    private final String endpoint;

    public AnthropicProvider(AgentConfig cfg) {
        this.cfg = cfg;
        this.endpoint = (cfg.getBaseUrl() == null || cfg.getBaseUrl().isEmpty()
                ? "https://api.anthropic.com" : trimSlash(cfg.getBaseUrl()))
                + "/v1/messages";
        this.http = new OkHttpClient.Builder()
                .callTimeout(Duration.ofSeconds(cfg.getTimeoutSeconds()))
                .build();
    }

    @Override
    public String complete(String systemPrompt, String userPrompt) throws IOException {
        ObjectNode body = M.createObjectNode();
        body.put("model", cfg.getModel());
        body.put("max_tokens", cfg.getMaxTokens());
        body.put("temperature", cfg.getTemperature());
        if (systemPrompt != null && !systemPrompt.isEmpty()) body.put("system", systemPrompt);
        ArrayNode messages = body.putArray("messages");
        ObjectNode msg = messages.addObject();
        msg.put("role", "user");
        msg.put("content", userPrompt);

        Request req = new Request.Builder()
                .url(endpoint)
                .header("x-api-key", nullSafe(cfg.getApiKey()))
                .header("anthropic-version", "2023-06-01")
                .header("content-type", "application/json")
                .post(RequestBody.create(M.writeValueAsBytes(body), JSON))
                .build();

        try (Response resp = http.newCall(req).execute()) {
            String text = bodyString(resp.body());
            if (!resp.isSuccessful()) {
                throw new IOException("Anthropic request failed (" + resp.code() + "): " + text);
            }
            JsonNode root = M.readTree(text);
            JsonNode content = root.path("content");
            StringBuilder sb = new StringBuilder();
            if (content.isArray()) {
                for (JsonNode block : content) {
                    if ("text".equals(block.path("type").asText())) {
                        sb.append(block.path("text").asText());
                    }
                }
            }
            return sb.toString();
        }
    }

    @Override public String providerName() { return "anthropic"; }
    @Override public String modelName() { return cfg.getModel(); }

    private static String trimSlash(String s) {
        return s.endsWith("/") ? s.substring(0, s.length() - 1) : s;
    }
    private static String nullSafe(String s) { return s == null ? "" : s; }
    private static String bodyString(ResponseBody body) throws IOException {
        return body == null ? "" : body.string();
    }
}
