package net.enelson.soplocales;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.entity.Player;

public final class LocalesPlaceholder extends PlaceholderExpansion {
    private final SopLocales plugin;
    private final String identifier;

    public LocalesPlaceholder(SopLocales plugin, String identifier) {
        this.plugin = plugin;
        this.identifier = identifier;
    }

    @Override
    public boolean canRegister() {
        return true;
    }

    @Override
    public String getAuthor() {
        return "E_NeLsOn";
    }

    @Override
    public String getIdentifier() {
        return identifier;
    }

    @Override
    public String getVersion() {
        return plugin.getDescription().getVersion();
    }

    @Override
    public String getPlugin() {
        return plugin.getName();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public String onPlaceholderRequest(Player player, String params) {
        if (params == null || params.isEmpty()) {
            return null;
        }

        boolean colored = params.endsWith("_c");
        String normalized = colored ? params.substring(0, params.length() - 2) : params;
        String[] parts = normalized.split("_", 2);
        if (parts.length != 2) {
            return null;
        }

        String message = plugin.getLocaleService().getMessage(player, parts[0], parts[1]);
        return colored ? plugin.color(message) : message;
    }
}
