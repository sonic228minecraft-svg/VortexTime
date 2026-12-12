package ru.vortex.vortextime;

import net.md_5.bungee.api.ChatColor;
import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.Bukkit;
import org.bukkit.block.Block;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Locale;

public final class Util {

    public static final String PREFIX = gradient("[VortexTime]", 0x8A2BE2, 0x00D4FF, true) + ChatColor.RESET + " ";

    private Util() {
    }

    public static String color(String text) {
        return text == null ? "" : ChatColor.translateAlternateColorCodes('&', text);
    }

    public static String gradient(String text, int from, int to, boolean bold) {
        StringBuilder sb = new StringBuilder();
        int len = text.length();
        for (int i = 0; i < len; i++) {
            double t = len <= 1 ? 0.0 : (double) i / (double) (len - 1);
            int r = (int) Math.round(((from >> 16) & 0xFF) * (1.0 - t) + ((to >> 16) & 0xFF) * t);
            int g = (int) Math.round(((from >> 8) & 0xFF) * (1.0 - t) + ((to >> 8) & 0xFF) * t);
            int b = (int) Math.round((from & 0xFF) * (1.0 - t) + (to & 0xFF) * t);
            sb.append(ChatColor.of(String.format("#%02X%02X%02X", r, g, b)));
            if (bold) {
                sb.append(ChatColor.BOLD);
            }
            sb.append(text.charAt(i));
        }
        return sb.toString();
    }

    public static void send(CommandSender sender, String message) {
        sender.sendMessage(PREFIX + color(message));
    }

    public static void broadcast(String message) {
        Bukkit.broadcastMessage(PREFIX + color(message));
    }

    public static void actionBar(Player player, String message) {
        player.spigot().sendMessage(ChatMessageType.ACTION_BAR, TextComponent.fromLegacyText(color(message)));
    }

    public static String money(double value) {
        return "$" + String.format(Locale.US, "%,.2f", value);
    }

    public static String coords(Block block) {
        return "X: " + block.getX() + " Y: " + block.getY() + " Z: " + block.getZ();
    }

    public static String progressBar(double progress, int length) {
        int filled = (int) Math.round(Math.max(0.0, Math.min(1.0, progress)) * length);
        StringBuilder sb = new StringBuilder("&d");
        for (int i = 0; i < length; i++) {
            if (i == filled) {
                sb.append("&8");
            }
            sb.append('|');
        }
        return sb.toString();
    }
}
