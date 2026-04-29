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

/** Local Ollama server (default http://localhost:11434). Uses /api/chat with stream=false. */
public class OllamaProvider implements LlmClient {

    private static final MediaType JSON = MediaType.get("application/json; charset=utf-8");
    private static final ObjectMapper M = new ObjectMapper();

    private final AgentConfig cfg;
    private final OkHttpClient http;
    private final String endpoint;

    public OllamaProvider(AgentConfig cfg) {
        this.cfg = cfg;
        String base = (cfg.getBaseUrl() == null || cfg.getBaseUrl().isEmpty())
                ? "http://localhost:11434" : trimSlash(cfg.getBaseUrl());
        this.endpoint = base + "/api/chat";
        this.http = new OkHttpClient.Builder()
                .callTimeout(Duration.ofSeconds(cfg.getTimeoutSeconds()))
                .build();
    }

    @Override
    public String complete(String systemPrompt, String userPrompt) throws IOException {
        ObjectNode body = M.createObjectNode();
        body.put("model", cfg.getModel());
        body.put("stream", false);
        ObjectNode options = body.putObject("options");
        options.put("temperature", cfg.getTemperature());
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
                .header("Content-Type", "application/json")
                .post(RequestBody.create(M.writeValueAsBytes(body), JSON))
                .build();

        try (Response resp = http.newCall(req).execute()) {
            String text = bodyString(resp.body());
            if (!resp.isSuccessful()) {
                throw new IOException("Ollama request failed (" + resp.code() + "): " + text);
            }
            JsonNode root = M.readTree(text);
            return root.path("message").path("content").asText("");
        }
    }

    @Override public String providerName() { return "ollama"; }
    @Override public String modelName() { return cfg.getModel(); }

    private static String trimSlash(String s) {
        return s.endsWith("/") ? s.substring(0, s.length() - 1) : s;
    }
    private static String bodyString(ResponseBody body) throws IOException {
        return body == null ? "" : body.string();
    }
}
