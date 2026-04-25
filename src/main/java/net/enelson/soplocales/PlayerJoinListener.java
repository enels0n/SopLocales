package net.enelson.soplocales;

import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

public final class PlayerJoinListener implements Listener {
    private final SopLocales plugin;

    public PlayerJoinListener(SopLocales plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        plugin.getLocaleService().syncPlayer(event.getPlayer());
    }
}
