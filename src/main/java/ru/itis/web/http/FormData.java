package ru.itis.web.http;

import java.io.IOException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

import com.sun.net.httpserver.HttpExchange;

/** Читает ограниченную по размеру HTML-форму и отклоняет неоднозначные повторяющиеся поля. */
public record FormData(String title, String videoUrl) {
    private static final int MAX_BYTES = 16 * 1024;

    public static FormData read(HttpExchange exchange) throws IOException {
        String type = exchange.getRequestHeaders().getFirst("Content-Type");
        if (type == null || !type.split(";", 2)[0].trim().equalsIgnoreCase("application/x-www-form-urlencoded")) {
            throw HttpRequestException.unsupportedForm();
        }
        byte[] body = exchange.getRequestBody().readNBytes(MAX_BYTES + 1);
        if (body.length > MAX_BYTES) { throw HttpRequestException.formTooLarge(); }
        try {
            Map<String, String> fields = new HashMap<>();
            for (String pair : new String(body, StandardCharsets.UTF_8).split("&")) {
                if (pair.isEmpty()) { continue; }
                String[] parts = pair.split("=", 2);
                String key = URLDecoder.decode(parts[0], StandardCharsets.UTF_8);
                String value = parts.length == 2 ? URLDecoder.decode(parts[1], StandardCharsets.UTF_8) : "";
                if (fields.putIfAbsent(key, value) != null) { throw HttpRequestException.invalidForm(); }
            }
            return new FormData(fields.getOrDefault("title", ""), fields.getOrDefault("videoUrl", ""));
        } catch (IllegalArgumentException exception) {
            throw HttpRequestException.invalidForm();
        }
    }

    public boolean incomplete() { return title.isBlank() || videoUrl.isBlank(); }
}
