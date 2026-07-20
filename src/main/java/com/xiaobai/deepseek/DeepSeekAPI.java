package com.xiaobai.deepseek;

import com.google.gson.*;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class DeepSeekAPI {

    private static final Map<UUID, Integer> tokenMap = new HashMap<>();

    public static String sendRequest(UUID uuid) throws Exception {
        DeepSeekPlugin plugin = DeepSeekPlugin.getInstance();

        JsonObject root = new JsonObject();
        root.addProperty("model", plugin.getModelName());
        root.addProperty("stream", false);

        JsonArray messages = new JsonArray();
        List<JsonObject> history = SessionManager.getHistory(uuid);
        for (JsonObject msg : history) {
            messages.add(msg);
        }
        root.add("messages", messages);

        HttpURLConnection conn = getHttpURLConnection(plugin);

        try (OutputStream os = conn.getOutputStream()) {
            byte[] input = root.toString().getBytes(StandardCharsets.UTF_8);
            os.write(input, 0, input.length);
        }

        int code = conn.getResponseCode();
        InputStream stream = (code >= 200 && code < 300) ? conn.getInputStream() : conn.getErrorStream();
        String response = readStream(stream);

        if (code >= 200 && code < 300) {
            JsonParser parser = new JsonParser();
            JsonObject jsonResponse = parser.parse(response).getAsJsonObject();

            if (jsonResponse.has("usage")) {
                JsonObject usage = jsonResponse.getAsJsonObject("usage");
                int totalTokens = usage.get("total_tokens").getAsInt();
                tokenMap.put(uuid, totalTokens);
            }

            if (jsonResponse.has("choices")) {
                JsonArray choices = jsonResponse.getAsJsonArray("choices");
                if (choices.size() > 0) {
                    JsonObject firstChoice = choices.get(0).getAsJsonObject();
                    JsonObject message = firstChoice.getAsJsonObject("message");
                    return message.get("content").getAsString();
                }
            }
            return null;
        } else {
            plugin.getLogger().severe("API 错误码: " + code);
            plugin.getLogger().severe("返回内容: " + response);
            throw new Exception("API 请求失败，HTTP Code: " + code);
        }
    }

    private static HttpURLConnection getHttpURLConnection(DeepSeekPlugin plugin) throws IOException {
        URL url = new URL(plugin.getApiUrl());
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("POST");
        conn.setDoOutput(true);
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(30000);
        // 关键修改：去掉 charset 后缀
        conn.setRequestProperty("Content-Type", "application/json");
        conn.setRequestProperty("Accept", "application/json");
        conn.setRequestProperty("Authorization", "Bearer " + plugin.getApiKey());
        return conn;
    }

    private static String readStream(InputStream stream) throws IOException {
        StringBuilder response = new StringBuilder();
        try (BufferedReader br = new BufferedReader(
                new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) {
                response.append(line);
            }
        }
        return response.toString();
    }

    public static Integer getLastTokens(UUID uuid) {
        return tokenMap.get(uuid);
    }
}