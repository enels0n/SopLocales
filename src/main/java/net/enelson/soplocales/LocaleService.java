package net.enelson.soplocales;

import com.google.gson.JsonObject;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.sql.SQLException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class LocaleService {
    private static final String FALLBACK_MESSAGE = "!!! MISSING MESSAGE !!!";

    private final SopLocales plugin;
    private final LocaleRepository repository;
    private final String defaultLanguage;

    private final Map<String, String> users = new ConcurrentHashMap<String, String>();
    private volatile Map<String, JsonObject> locales = new ConcurrentHashMap<String, JsonObject>();
    private volatile long lastKnownUpdate;

    public LocaleService(SopLocales plugin, LocaleRepository repository, String defaultLanguage) {
        this.plugin = plugin;
        this.repository = repository;
        this.defaultLanguage = defaultLanguage;
    }

    public void loadAllTranslations() throws SQLException {
        this.locales = new ConcurrentHashMap<String, JsonObject>(repository.loadTranslations());
        this.lastKnownUpdate = repository.getLatestUpdate();
    }

    public void checkForUpdates() throws SQLException {
        long latest = repository.getLatestUpdate();
        if (latest > lastKnownUpdate) {
            loadAllTranslations();
            plugin.getLogger().info("Translations updated from DB.");
        }
    }

    public void syncOnlinePlayers() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            syncPlayer(player);
        }
    }

    public void syncPlayer(Player player) {
        try {
            String language = repository.getLanguage(player.getUniqueId().toString());
            if (language == null) {
                setLanguage(player, defaultLanguage);
                if (plugin.getConfig().getBoolean("choose-language-on-join", true)) {
                    Bukkit.getScheduler().runTaskLater(plugin, new Runnable() {
                        @Override
                        public void run() {
                            if (!player.isOnline()) {
                                return;
                            }
                            String playerLocale = player.getLocale();
                            if (!checkLanguage(playerLocale)) {
                                playerLocale = defaultLanguage;
                            }
                            try {
                                repository.setLanguage(player.getUniqueId().toString(), playerLocale);
                                setLanguage(player, playerLocale);
                            } catch (SQLException exception) {
                                plugin.getLogger().warning("Unable to save language for " + player.getName() + ": " + exception.getMessage());
                            }
                        }
                    }, 20L);
                }
                return;
            }

            if (!checkLanguage(language)) {
                language = defaultLanguage;
                repository.setLanguage(player.getUniqueId().toString(), language);
            }
            setLanguage(player, language);
        } catch (SQLException exception) {
            plugin.getLogger().warning("Unable to sync locale for " + player.getName() + ": " + exception.getMessage());
            setLanguage(player, defaultLanguage);
        }
    }

    public String getMessage(Player player, String category, String key) {
        String language = player == null ? defaultLanguage : getLanguage(player);
        String value = getMessageFromLocale(language, category, key);
        if ((value == null || FALLBACK_MESSAGE.equals(value)) && !defaultLanguage.equals(language)) {
            String fallback = getMessageFromLocale(defaultLanguage, category, key);
            if (fallback != null && !FALLBACK_MESSAGE.equals(fallback)) {
                return fallback;
            }
        }
        return value == null ? FALLBACK_MESSAGE : value;
    }

    public String getLanguage(Player player) {
        String language = users.get(player.getUniqueId().toString());
        return language == null ? defaultLanguage : language;
    }

    public void setLanguage(Player player, String language) {
        users.put(player.getUniqueId().toString(), language);
    }

    public void updateLanguage(Player player, String language) throws SQLException {
        setLanguage(player, language);
        repository.setLanguage(player.getUniqueId().toString(), language);
    }

    public boolean checkLanguage(String language) {
        return locales.containsKey(language);
    }

    public String getDefaultLanguage() {
        return defaultLanguage;
    }

    private String getMessageFromLocale(String language, String category, String key) {
        JsonObject languageObject = locales.get(language);
        if (languageObject != null) {
            JsonObject categoryObject = languageObject.has(category) ? languageObject.getAsJsonObject(category) : null;
            if (categoryObject != null && categoryObject.has(key)) {
                return categoryObject.get(key).getAsString();
            }
        }

        try {
            repository.insertIfMissing(language, category, key);
        } catch (SQLException exception) {
            plugin.getLogger().warning("Unable to insert fallback locale line: " + exception.getMessage());
        }

        JsonObject newLanguageObject = languageObject == null ? new JsonObject() : languageObject;
        JsonObject newCategoryObject = newLanguageObject.has(category) ? newLanguageObject.getAsJsonObject(category) : new JsonObject();
        newCategoryObject.addProperty(key, FALLBACK_MESSAGE);
        newLanguageObject.add(category, newCategoryObject);
        locales.put(language, newLanguageObject);
        plugin.getLogger().warning("Missing translation: " + language + " | " + category + " | " + key);
        return FALLBACK_MESSAGE;
    }
}
