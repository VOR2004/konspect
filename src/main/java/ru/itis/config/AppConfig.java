package ru.itis.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Читает настройки из переменных окружения и необязательного локального файла. */
public final class AppConfig {
    private final Properties properties = new Properties();

    public AppConfig() throws IOException {
        String file = System.getenv("KONSPECT_CONFIG");
        if (file != null && !file.isBlank()) {
            try (var reader = Files.newBufferedReader(Path.of(file), StandardCharsets.UTF_8)) {
                properties.load(reader);
            }
        }
    }

    public String get(String name, String fallback) {
        return System.getenv().getOrDefault(name, properties.getProperty(name, fallback));
    }

    public String require(String name) {
        String value = get(name, "");
        if (value.isBlank()) {
            throw ConfigurationException.missing(name);
        }
        return value;
    }
}
