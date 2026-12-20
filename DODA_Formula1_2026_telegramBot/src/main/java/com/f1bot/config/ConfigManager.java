package com.f1bot.config;

import org.apache.commons.configuration2.Configuration;
import org.apache.commons.configuration2.builder.fluent.Configurations;
import org.apache.commons.configuration2.ex.ConfigurationException;
import java.io.File;

public class ConfigManager {
    private static ConfigManager instance;
    private final Configuration config;

    private ConfigManager() throws ConfigurationException {
        config = new Configurations().properties(new File("config.properties"));
        if (getBotToken().isBlank() || getBotToken().equals("INSERISCI_TOKEN")
                || getBotUsername().isBlank() || getBotUsername().equals("INSERISCI_USERNAME")) {
            throw new IllegalArgumentException("Compila config.properties");
        }
    }

    public static ConfigManager getInstance() throws ConfigurationException {
        if (instance == null) {
            instance = new ConfigManager();
        }
        return instance;
    }

    public String getBotToken() {
        return config.getString("BOT_TOKEN", "").trim();
    }

    public String getBotUsername() {
        return config.getString("BOT_USERNAME", "").trim().replaceFirst("^@", "");
    }

    public String getDbPath() {
        return config.getString("DB_PATH", "f1_2026.db");
    }
}
