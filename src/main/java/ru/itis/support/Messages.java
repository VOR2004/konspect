package ru.itis.support;

import java.util.Locale;
import java.util.ResourceBundle;

/** Русские сообщения приложения; тексты хранятся отдельно от обработки запросов и задач. */
public final class Messages {
    private static final ResourceBundle TEXT = ResourceBundle.getBundle("messages", Locale.ROOT);

    private Messages() { }

    public static String get(String key, Object... arguments) {
        String message = TEXT.getString(key);
        return arguments.length == 0 ? message : message.formatted(arguments);
    }
}
