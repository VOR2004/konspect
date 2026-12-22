package ru.itis.support;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** Загружает текстовые ресурсы, поставляемые вместе с приложением. */
public final class ClasspathResources {
    private ClasspathResources() { }

    public static String text(String path) throws IOException {
        try (var input = ClasspathResources.class.getResourceAsStream(path)) {
            if (input == null) { throw new IOException("Missing application resource: " + path); }
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    public static String requiredText(String path) {
        try { return text(path); }
        catch (IOException exception) { throw new IllegalStateException(exception); }
    }
}
