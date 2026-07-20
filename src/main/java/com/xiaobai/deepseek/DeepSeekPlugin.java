package com.xiaobai.deepseek;

import org.bukkit.plugin.java.JavaPlugin;
import java.io.File;

public class DeepSeekPlugin extends JavaPlugin {

    private static DeepSeekPlugin instance;
    private String apiKey;
    private String apiUrl;
    private String systemPrompt;
    private String modelName;
    private int cooldownSeconds;
    private int maxHistory;
    private int maxReplyLength;
    private int retryTimes;
    private boolean enableMemory;

    @Override
    public void onEnable() {
        instance = this;
        saveDefaultConfig();
        reloadConfigSettings();

        getCommand("ask").setExecutor(new AskCommand());
        getLogger().info("DeepSeek AI 插件已加载！");

        if (enableMemory) {
            File dataFolder = getDataFolder();
            if (!dataFolder.exists()) dataFolder.mkdirs();
            SessionManager.loadSessions(new File(dataFolder, "sessions.json"));
        }
    }

    @Override
    public void onDisable() {
        if (enableMemory) {
            File dataFolder = getDataFolder();
            if (!dataFolder.exists()) dataFolder.mkdirs();
            SessionManager.saveSessions(new File(dataFolder, "sessions.json"));
        }
        SessionManager.clearAll();
    }

    public void reloadConfigSettings() {
        reloadConfig();
        apiKey = getConfig().getString("api-key");
        apiUrl = getConfig().getString("api-url", "https://api.deepseek.com/chat/completions");
        systemPrompt = getConfig().getString("system-prompt", "你是一个在Minecraft游戏中的助手，回答要简洁有趣。");
        modelName = getConfig().getString("model-name", "deepseek-chat");
        cooldownSeconds = getConfig().getInt("cooldown-seconds", 5);
        maxHistory = getConfig().getInt("max-history", 10);
        maxReplyLength = getConfig().getInt("max-reply-length", 300);
        retryTimes = getConfig().getInt("retry-times", 1);
        enableMemory = getConfig().getBoolean("enable-memory", true);
    }

    public static DeepSeekPlugin getInstance() { return instance; }

    public String getApiKey() { return apiKey; }
    public String getApiUrl() { return apiUrl; }
    public String getSystemPrompt() { return systemPrompt; }
    public String getModelName() { return modelName; }
    public int getCooldownSeconds() { return cooldownSeconds; }
    public int getMaxHistory() { return maxHistory; }
    public int getMaxReplyLength() { return maxReplyLength; }
    public int getRetryTimes() { return retryTimes; }
    public boolean isEnableMemory() { return enableMemory; }
}