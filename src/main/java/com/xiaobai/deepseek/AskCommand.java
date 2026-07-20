package com.xiaobai.deepseek;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class AskCommand implements CommandExecutor {

    private final Map<UUID, Long> cooldowns = new HashMap<>();

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        // ----- 处理 /ask clear -----
        if (args.length == 1 && args[0].equalsIgnoreCase("clear")) {
            if (sender instanceof Player) {
                Player p = (Player) sender;
                if (!p.hasPermission("deepseek.clear")) {
                    p.sendMessage(ChatColor.RED + "你没有权限清空记忆！");
                    return true;
                }
                SessionManager.clearSession(p.getUniqueId());
                p.sendMessage(ChatColor.GREEN + "你的对话记忆已清空！");
            } else {
                sender.sendMessage("控制台没有会话记忆。");
            }
            return true;
        }

        // ----- 检查权限（玩家）-----
        if (sender instanceof Player && !sender.hasPermission("deepseek.use")) {
            sender.sendMessage(ChatColor.RED + "你没有使用此命令的权限！");
            return true;
        }

        // ----- 参数检查 -----
        if (args.length == 0) {
            sender.sendMessage(ChatColor.YELLOW + "用法: /ask <你的问题> 或 /ask clear");
            return true;
        }

        // ----- 冷却检查（仅玩家）-----
        if (sender instanceof Player) {
            Player player = (Player) sender;
            UUID uuid = player.getUniqueId();
            long now = System.currentTimeMillis();
            if (cooldowns.containsKey(uuid)) {
                int cooldown = DeepSeekPlugin.getInstance().getCooldownSeconds();
                long remain = cooldowns.get(uuid) + cooldown * 1000L - now;
                if (remain > 0) {
                    player.sendMessage(ChatColor.RED + "冷却中，请等待 " + (remain / 1000 + 1) + " 秒。");
                    return true;
                }
            }
            cooldowns.put(uuid, now);
        }

        // ----- 拼接问题 -----
        StringBuilder message = new StringBuilder();
        for (String arg : args) {
            message.append(arg).append(" ");
        }
        String userInput = message.toString().trim();

        // ----- 准备发送（玩家/控制台不同处理）-----
        if (sender instanceof Player) {
            Player player = (Player) sender;
            UUID uuid = player.getUniqueId();

            if (SessionManager.getHistory(uuid).isEmpty()) {
                String sys = DeepSeekPlugin.getInstance().getSystemPrompt();
                SessionManager.addMessage(uuid, "system", sys);
            }
            SessionManager.addMessage(uuid, "user", userInput);

            player.sendMessage(ChatColor.GRAY + "🤖 DeepSeek 正在思考中...");

            Bukkit.getScheduler().runTaskAsynchronously(DeepSeekPlugin.getInstance(), () -> {
                try {
                    String reply = sendWithRetry(uuid);
                    Bukkit.getScheduler().runTask(DeepSeekPlugin.getInstance(), () -> sendReplyToPlayer(player, reply, uuid));
                } catch (Exception e) {
                    e.printStackTrace();
                    Bukkit.getScheduler().runTask(DeepSeekPlugin.getInstance(), () -> player.sendMessage(ChatColor.RED + "请求失败: " + e.getMessage()));
                }
            });
        } else {
            sender.sendMessage("正在向 DeepSeek 提问...");
            Bukkit.getScheduler().runTaskAsynchronously(DeepSeekPlugin.getInstance(), () -> {
                try {
                    UUID tempUuid = UUID.randomUUID();
                    SessionManager.addMessage(tempUuid, "system", DeepSeekPlugin.getInstance().getSystemPrompt());
                    SessionManager.addMessage(tempUuid, "user", userInput);
                    String reply = sendWithRetry(tempUuid);
                    SessionManager.clearSession(tempUuid);
                    Bukkit.getScheduler().runTask(DeepSeekPlugin.getInstance(), () -> sender.sendMessage(ChatColor.AQUA + "DeepSeek: " + ChatColor.WHITE + reply));
                } catch (Exception e) {
                    e.printStackTrace();
                    Bukkit.getScheduler().runTask(DeepSeekPlugin.getInstance(), () -> sender.sendMessage(ChatColor.RED + "请求失败: " + e.getMessage()));
                }
            });
        }

        return true;
    }

    private String sendWithRetry(UUID uuid) throws Exception {
        int retries = DeepSeekPlugin.getInstance().getRetryTimes();
        Exception lastEx = null;
        for (int i = 0; i <= retries; i++) {
            try {
                return DeepSeekAPI.sendRequest(uuid);
            } catch (Exception e) {
                lastEx = e;
                if (i < retries) {
                    try { Thread.sleep(1000); } catch (InterruptedException ignored) {}
                }
            }
        }
        throw new Exception("重试 " + retries + " 次后仍然失败", lastEx);
    }

    private void sendReplyToPlayer(Player player, String reply, UUID uuid) {
        if (reply == null || reply.isEmpty()) {
            player.sendMessage(ChatColor.RED + "DeepSeek 返回空结果，请检查控制台日志。");
            return;
        }

        int maxLen = DeepSeekPlugin.getInstance().getMaxReplyLength();
        if (reply.length() > maxLen) {
            reply = reply.substring(0, maxLen) + "...";
        }

        String formatted = formatMarkdown(reply);
        Integer tokens = DeepSeekAPI.getLastTokens(uuid);
        String tokenInfo = (tokens != null) ? " (消耗 " + tokens + " tokens)" : "";

        player.sendMessage(ChatColor.AQUA + "DeepSeek: " + ChatColor.WHITE + formatted + tokenInfo);
        SessionManager.addMessage(uuid, "assistant", reply);
    }

    private String formatMarkdown(String text) {
        text = text.replaceAll("\\*\\*(.+?)\\*\\*", "§l$1§r");
        text = text.replaceAll("\\*(.+?)\\*", "§o$1§r");
        text = text.replaceAll("`(.+?)`", "§7$1§r");
        text = text.replaceAll("```[a-zA-Z]*\\n?(.*?)\\n?```", "§7$1§r");
        return text;
    }
}