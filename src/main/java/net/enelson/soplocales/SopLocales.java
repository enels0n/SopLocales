package net.enelson.soplocales;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import net.enelson.sopli.lib.SopLib;
import net.enelson.sopli.lib.database.DatabaseConfig;
import net.enelson.sopli.lib.database.SopDatabase;
import net.enelson.sopli.lib.text.TextUtils;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public final class SopLocales extends JavaPlugin {
    private static SopLocales instance;

    private final TextUtils textUtils = new TextUtils();
    private final List<PlaceholderExpansion> placeholders = new ArrayList<PlaceholderExpansion>();

    private SopDatabase database;
    private LocaleRepository repository;
    private LocaleService localeService;
    private BukkitTask updateTask;

    public static SopLocales getInstance() {
        return instance;
    }

    @Override
    public void onEnable() {
        instance = this;
        saveDefaultConfig();

        try {
            bootstrap();
        } catch (Exception exception) {
            getLogger().severe("Unable to enable SopLocales: " + exception.getMessage());
            exception.printStackTrace();
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        getServer().getPluginManager().registerEvents(new PlayerJoinListener(this), this);
        if (getCommand("soplocales") != null) {
            getCommand("soplocales").setExecutor(new SopLocalesCommand(this));
        }
        registerPlaceholders();
        startUpdateTask();
    }

    @Override
    public void onDisable() {
        if (updateTask != null) {
            updateTask.cancel();
            updateTask = null;
        }
        for (PlaceholderExpansion placeholder : placeholders) {
            try {
                placeholder.unregister();
            } catch (Exception ignored) {
            }
        }
        placeholders.clear();
        if (database != null) {
            database.close();
            database = null;
        }
        instance = null;
    }

    public void reloadPluginState() throws Exception {
        if (updateTask != null) {
            updateTask.cancel();
            updateTask = null;
        }
        reloadConfig();
        if (database != null) {
            database.close();
            database = null;
        }
        bootstrap();
        startUpdateTask();
    }

    public LocaleService getLocaleService() {
        return localeService;
    }

    public String message(CommandSender sender, String path) {
        return textUtils.color(getConfig().getString("messages." + path, ""));
    }

    public String color(String input) {
        return textUtils.color(input == null ? "" : input);
    }

    private void bootstrap() throws Exception {
        SopLib sopLib = SopLib.getInstance();
        if (sopLib == null) {
            throw new IllegalStateException("SopLib is not initialized.");
        }

        DatabaseConfig config = DatabaseConfig.mysql(
                getDatabaseString("host", "127.0.0.1"),
                getDatabaseInt("port", 3306),
                getDatabaseString("database", getConfig().getString("mysql.db", "minecraft"))
        )
                .credentials(
                        getDatabaseString("username", getConfig().getString("mysql.user", "root")),
                        getDatabaseString("password", getConfig().getString("mysql.pass", ""))
                )
                .poolName(getDatabaseString("pool-name", "SopLocales"))
                .maximumPoolSize(getDatabaseInt("maximum-pool-size", 10))
                .minimumIdle(getDatabaseInt("minimum-idle", 2))
                .connectionTimeout(getDatabaseLong("connection-timeout", 10000L))
                .idleTimeout(getDatabaseLong("idle-timeout", 600000L))
                .maxLifetime(getDatabaseLong("max-lifetime", 1800000L))
                .build();

        this.database = sopLib.getDatabaseService().createDatabase(config);
        this.repository = new LocaleRepository(this, database, normalizeTablePrefix(getDatabaseString("table-prefix", getConfig().getString("mysql.prefix", "soplocales"))));
        this.repository.initialize();
        this.localeService = new LocaleService(this, repository, getConfig().getString("default-language", "en_en"));
        this.localeService.loadAllTranslations();
        this.localeService.syncOnlinePlayers();
    }

    public String getFallbackMessage() {
        return getConfig().getString("fallback-message", "!!! MISSING MESSAGE !!!");
    }

    private String getDatabaseString(String key, String fallback) {
        return getConfig().getString("database." + key, fallback);
    }

    private int getDatabaseInt(String key, int fallback) {
        return getConfig().getInt("database." + key, fallback);
    }

    private long getDatabaseLong(String key, long fallback) {
        return getConfig().getLong("database." + key, fallback);
    }

    private String normalizeTablePrefix(String prefix) {
        if (prefix == null || prefix.trim().isEmpty()) {
            return "soplocales_";
        }
        return prefix.endsWith("_") ? prefix.substring(0, prefix.length() - 1) : prefix;
    }

    private void registerPlaceholders() {
        if (!Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            return;
        }

        registerPlaceholder("soplocales");
    }

    private void registerPlaceholder(String identifier) {
        LocalesPlaceholder placeholder = new LocalesPlaceholder(this, identifier);
        placeholder.register();
        placeholders.add(placeholder);
    }

    private void startUpdateTask() {
        long intervalTicks = Math.max(20L, getConfig().getLong("check-updates-interval-seconds", 60L) * 20L);
        this.updateTask = Bukkit.getScheduler().runTaskTimerAsynchronously(this, new Runnable() {
            @Override
            public void run() {
                try {
                    localeService.checkForUpdates();
                } catch (Exception exception) {
                    getLogger().warning("Unable to check locale updates: " + exception.getMessage());
                }
            }
        }, intervalTicks, intervalTicks);
    }
}
