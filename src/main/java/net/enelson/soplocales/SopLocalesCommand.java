package net.enelson.soplocales;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public final class SopLocalesCommand implements CommandExecutor {
    private final SopLocales plugin;

    public SopLocalesCommand(SopLocales plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            for (String line : plugin.getConfig().getStringList("messages.usage")) {
                sender.sendMessage(plugin.color(line));
            }
            return true;
        }

        if ("changelocale".equalsIgnoreCase(args[0])) {
            if (!(sender instanceof Player)) {
                sender.sendMessage(plugin.message(sender, "player-only"));
                return true;
            }
            if (args.length != 2) {
                for (String line : plugin.getConfig().getStringList("messages.usage")) {
                    sender.sendMessage(plugin.color(line));
                }
                return true;
            }

            Player player = (Player) sender;
            if (!plugin.getLocaleService().checkLanguage(args[1])) {
                player.sendMessage(plugin.message(player, "unknown-language").replace("{language}", args[1]));
                return true;
            }

            try {
                plugin.getLocaleService().updateLanguage(player, args[1]);
                player.sendMessage(plugin.message(player, "changed").replace("{language}", args[1]));
            } catch (Exception exception) {
                player.sendMessage(plugin.message(player, "offline"));
            }
            return true;
        }

        if ("reload".equalsIgnoreCase(args[0])) {
            if (!sender.isOp() && !sender.hasPermission("soplocales.admin")) {
                sender.sendMessage(plugin.message(sender, "no-permission"));
                return true;
            }

            try {
                plugin.reloadPluginState();
                sender.sendMessage(plugin.message(sender, "reloaded"));
            } catch (Exception exception) {
                sender.sendMessage(plugin.message(sender, "reload-failed").replace("{error}", exception.getMessage()));
            }
            return true;
        }

        sender.sendMessage(plugin.message(sender, "unknown-subcommand"));
        return true;
    }
}
