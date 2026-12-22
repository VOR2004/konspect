package ru.itis.config;

import ru.itis.support.Messages;

/** Сообщает об отсутствующих или несовместимых настройках запуска. */
public final class ConfigurationException extends IllegalArgumentException {
    private ConfigurationException(String key, Object... arguments) {
        super(Messages.get(key, arguments));
    }

    public static ConfigurationException missing(String name) { return new ConfigurationException("config.missing", name); }
    public static ConfigurationException mode() { return new ConfigurationException("config.mode"); }
    public static ConfigurationException authMode() { return new ConfigurationException("config.auth.mode"); }
    public static ConfigurationException tablePrefix() { return new ConfigurationException("config.table.prefix"); }
}
