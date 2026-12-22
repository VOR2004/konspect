package ru.itis.web.http;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import ru.itis.support.Messages;
import ru.itis.web.view.Pages;

import com.sun.net.httpserver.HttpExchange;

/** Отправляет HTML, JSON и перенаправления с общими заголовками безопасности. */
public final class HttpResponses {
    private static final String PAGE_POLICY =
            "default-src 'none'; style-src 'self'; form-action 'self'; frame-ancestors 'none'; base-uri 'none'";

    private HttpResponses() { }

    public static boolean allow(HttpExchange exchange, String methods) throws IOException {
        if (methods.equals(exchange.getRequestMethod())) { return true; }
        exchange.getResponseHeaders().set("Allow", methods);
        html(exchange, 405, Pages.error(Messages.get("web.method")));
        return false;
    }

    public static void html(HttpExchange exchange, int status, String body) throws IOException {
        send(exchange, status, "text/html; charset=UTF-8", body.getBytes(StandardCharsets.UTF_8));
    }

    public static void json(HttpExchange exchange, int status, String body) throws IOException {
        send(exchange, status, "application/json; charset=UTF-8", body.getBytes(StandardCharsets.UTF_8));
    }

    public static void jsonError(HttpExchange exchange, int status, String messageKey) throws IOException {
        var body = new com.google.gson.JsonObject();
        body.addProperty("error", Messages.get(messageKey));
        json(exchange, status, body.toString());
    }

    public static void redirect(HttpExchange exchange, String location) throws IOException {
        exchange.getResponseHeaders().set("Location", location);
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        exchange.sendResponseHeaders(303, -1);
    }

    public static void send(HttpExchange exchange, int status, String type, byte[] body) throws IOException {
        exchange.getResponseHeaders().set("Content-Type", type);
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        exchange.getResponseHeaders().set("Content-Security-Policy", PAGE_POLICY);
        exchange.sendResponseHeaders(status, body.length);
        exchange.getResponseBody().write(body);
    }
}
