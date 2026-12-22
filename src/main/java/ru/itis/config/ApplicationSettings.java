package ru.itis.config;

import java.time.ZoneId;

/** Проверенные параметры запуска; режим определяет роль процесса в облаке. */
public record ApplicationSettings(boolean worker, int port, ZoneId zone) {
    public static ApplicationSettings from(AppConfig config) {
        boolean worker = switch (config.get("APP_MODE", "web")) {
            case "web" -> false;
            case "worker" -> true;
            default -> throw ConfigurationException.mode();
        };
        return new ApplicationSettings(worker, Integer.parseInt(config.get("PORT", "8080")),
                ZoneId.of(config.get("APP_TIMEZONE", "Europe/Moscow")));
    }
}
