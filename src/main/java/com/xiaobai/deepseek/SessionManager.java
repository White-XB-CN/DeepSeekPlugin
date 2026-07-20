package com.xiaobai.deepseek;

import com.google.gson.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;

public class SessionManager {
    private static final Map<UUID, List<JsonObject>> sessions = new HashMap<>();

    public static List<JsonObject> getHistory(UUID uuid) {
        return sessions.computeIfAbsent(uuid, k -> new ArrayList<>());
    }

    public static void addMessage(UUID uuid, String role, String content) {
        List<JsonObject> history = getHistory(uuid);
        JsonObject msg = new JsonObject();
        msg.addProperty("role", role);
        msg.addProperty("content", content);
        history.add(msg);

        int max = DeepSeekPlugin.getInstance().getMaxHistory();
        while (history.size() > max) {
            if (!history.isEmpty() && "system".equals(history.get(0).get("role").getAsString())) {
                if (history.size() > 1) {
                    history.remove(1);
                } else {
                    break;
                }
            } else {
                history.remove(0);
            }
        }
    }

    public static void clearSession(UUID uuid) {
        sessions.remove(uuid);
    }

    public static void clearAll() {
        sessions.clear();
    }

    public static void saveSessions(File file) {
        if (!DeepSeekPlugin.getInstance().isEnableMemory()) return;
        try (Writer writer = new OutputStreamWriter(Files.newOutputStream(file.toPath()), StandardCharsets.UTF_8)) {
            JsonObject root = new JsonObject();
            for (Map.Entry<UUID, List<JsonObject>> entry : sessions.entrySet()) {
                JsonArray arr = new JsonArray();
                for (JsonObject obj : entry.getValue()) {
                    arr.add(obj);
                }
                root.add(entry.getKey().toString(), arr);
            }
            Gson gson = new GsonBuilder().setPrettyPrinting().create();
            gson.toJson(root, writer);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public static void loadSessions(File file) {
        if (!file.exists()) return;
        try (Reader reader = new InputStreamReader(Files.newInputStream(file.toPath()), StandardCharsets.UTF_8)) {
            JsonParser parser = new JsonParser();
            JsonObject root = parser.parse(reader).getAsJsonObject();
            for (Map.Entry<String, JsonElement> entry : root.entrySet()) {
                UUID uuid = UUID.fromString(entry.getKey());
                JsonArray arr = entry.getValue().getAsJsonArray();
                List<JsonObject> list = new ArrayList<>();
                for (JsonElement elem : arr) {
                    list.add(elem.getAsJsonObject());
                }
                sessions.put(uuid, list);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}