package ru.itis.web.handler;

import java.io.IOException;

import ru.itis.support.Messages;
import ru.itis.web.http.HttpResponses;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

/** Отдаёт отдельный CSS-ресурс, загруженный один раз при запуске сервера. */
public final class StylesHandler implements HttpHandler {
    private final byte[] stylesheet;

    public StylesHandler() throws IOException {
        try (var stream = getClass().getResourceAsStream("/web/styles.css")) {
            if (stream == null) { throw new IOException(Messages.get("web.styles.missing")); }
            stylesheet = stream.readAllBytes();
        }
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        if (HttpResponses.allow(exchange, "GET")) {
            HttpResponses.send(exchange, 200, "text/css; charset=UTF-8", stylesheet);
        }
    }
}
