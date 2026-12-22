package ru.itis.web.handler;

import java.io.IOException;
import java.util.Map;
import java.util.regex.Pattern;

import ru.itis.support.Messages;
import ru.itis.web.http.HttpRequestException;
import ru.itis.web.http.HttpResponses;
import ru.itis.web.view.Pages;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

/** Выбирает обработчик публичного маршрута и преобразует ошибки в HTML-ответы. */
public final class WebRouter implements HttpHandler {
    private static final Pattern PDF_PATH = Pattern.compile("/jobs/[a-fA-F0-9-]{36}/pdf");
    private final Map<String, HttpHandler> routes;
    private final HttpHandler pdf;

    public WebRouter(Map<String, HttpHandler> routes, HttpHandler pdf) {
        this.routes = Map.copyOf(routes);
        this.pdf = pdf;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        try {
            String path = exchange.getRequestURI().getPath();
            HttpHandler handler = routes.get(path);
            if (handler == null && PDF_PATH.matcher(path).matches()) { handler = pdf; }
            if (handler == null) {
                HttpResponses.html(exchange, 404, Pages.error(Messages.get("web.page.missing")));
            } else {
                handler.handle(exchange);
            }
        } catch (HttpRequestException exception) {
            HttpResponses.html(exchange, exception.status(), Pages.error(exception.getMessage()));
        } catch (RuntimeException exception) {
            System.err.println("Ошибка обработки HTTP-запроса: " + exception.getClass().getSimpleName());
            HttpResponses.html(exchange, 500, Pages.error(Messages.get("web.request.failed")));
        } finally {
            exchange.close();
        }
    }
}
