package net.enelson.soplocales;

import com.google.gson.JsonObject;
import net.enelson.sopli.lib.database.SopDatabase;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.HashMap;
import java.util.Map;

public final class LocaleRepository {
    private final SopLocales plugin;
    private final SopDatabase database;
    private final String prefix;

    public LocaleRepository(SopLocales plugin, SopDatabase database, String prefix) {
        this.plugin = plugin;
        this.database = database;
        this.prefix = prefix;
    }

    public void initialize() throws SQLException {
        database.execute("CREATE TABLE IF NOT EXISTS `" + prefix + "_users` ("
                + "`id` INT NOT NULL AUTO_INCREMENT,"
                + "`uuid` VARCHAR(36) NOT NULL,"
                + "`language` VARCHAR(10) NOT NULL DEFAULT 'en_en',"
                + "PRIMARY KEY (`id`),"
                + "UNIQUE KEY `uuid` (`uuid`)"
                + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci");

        database.execute("CREATE TABLE IF NOT EXISTS `" + prefix + "_translates` ("
                + "`language` VARCHAR(10) NOT NULL,"
                + "`category` VARCHAR(100) NOT NULL,"
                + "`message_key` VARCHAR(255) NOT NULL,"
                + "`value` TEXT,"
                + "`last_changed` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,"
                + "PRIMARY KEY (`language`, `category`, `message_key`)"
                + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci");
    }

    public String getLanguage(String uuid) throws SQLException {
        return database.withConnection(connection -> {
            PreparedStatement statement = null;
            ResultSet resultSet = null;
            try {
                statement = connection.prepareStatement("SELECT `language` FROM `" + prefix + "_users` WHERE `uuid` = ?");
                statement.setString(1, uuid);
                resultSet = statement.executeQuery();
                return resultSet.next() ? resultSet.getString("language") : null;
            } finally {
                closeQuietly(resultSet);
                closeQuietly(statement);
            }
        });
    }

    public void setLanguage(String uuid, String language) throws SQLException {
        database.withConnection(connection -> {
            PreparedStatement statement = null;
            try {
                statement = connection.prepareStatement(
                        "INSERT INTO `" + prefix + "_users` (`uuid`, `language`) VALUES (?, ?) " +
                                "ON DUPLICATE KEY UPDATE `language` = VALUES(`language`)"
                );
                statement.setString(1, uuid);
                statement.setString(2, language);
                statement.executeUpdate();
            } finally {
                closeQuietly(statement);
            }
        });
    }

    public Map<String, JsonObject> loadTranslations() throws SQLException {
        return database.withConnection(connection -> {
            PreparedStatement statement = null;
            ResultSet resultSet = null;
            try {
                statement = connection.prepareStatement(
                        "SELECT `language`, `category`, `message_key`, `value` FROM `" + prefix + "_translates`"
                );
                resultSet = statement.executeQuery();

                Map<String, JsonObject> loaded = new HashMap<String, JsonObject>();
                while (resultSet.next()) {
                    String language = resultSet.getString("language");
                    String category = resultSet.getString("category");
                    String key = resultSet.getString("message_key");
                    String value = resultSet.getString("value");

                    JsonObject languageObject = loaded.get(language);
                    if (languageObject == null) {
                        languageObject = new JsonObject();
                        loaded.put(language, languageObject);
                    }

                    JsonObject categoryObject = languageObject.has(category)
                            ? languageObject.getAsJsonObject(category)
                            : new JsonObject();
                    categoryObject.addProperty(key, value);
                    languageObject.add(category, categoryObject);
                }

                return loaded;
            } finally {
                closeQuietly(resultSet);
                closeQuietly(statement);
            }
        });
    }

    public long getLatestUpdate() throws SQLException {
        return database.withConnection(connection -> {
            PreparedStatement statement = null;
            ResultSet resultSet = null;
            try {
                statement = connection.prepareStatement(
                        "SELECT MAX(`last_changed`) AS `latest` FROM `" + prefix + "_translates`"
                );
                resultSet = statement.executeQuery();
                if (!resultSet.next()) {
                    return 0L;
                }
                Timestamp timestamp = resultSet.getTimestamp("latest");
                return timestamp == null ? 0L : timestamp.getTime();
            } finally {
                closeQuietly(resultSet);
                closeQuietly(statement);
            }
        });
    }

    public void insertIfMissing(String language, String category, String key) throws SQLException {
        String fallbackMessage = plugin.getFallbackMessage();
        database.withConnection(connection -> {
            PreparedStatement statement = null;
            try {
                statement = connection.prepareStatement(
                        "INSERT INTO `" + prefix + "_translates` (`language`, `category`, `message_key`, `value`) " +
                                "SELECT ?, ?, ?, ? FROM DUAL WHERE NOT EXISTS (" +
                                "SELECT 1 FROM `" + prefix + "_translates` WHERE `language` = ? AND `category` = ? AND `message_key` = ?)"
                );
                statement.setString(1, language);
                statement.setString(2, category);
                statement.setString(3, key);
                statement.setString(4, fallbackMessage);
                statement.setString(5, language);
                statement.setString(6, category);
                statement.setString(7, key);
                statement.executeUpdate();
            } finally {
                closeQuietly(statement);
            }
        });
    }

    private void closeQuietly(AutoCloseable closeable) {
        if (closeable == null) {
            return;
        }
        try {
            closeable.close();
        } catch (Exception ignored) {
        }
    }
}
