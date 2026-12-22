package ru.itis.web.handler;

import java.io.IOException;

import ru.itis.web.http.HttpResponses;
import ru.itis.web.view.Pages;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

/** Показывает форму создания задачи; проверка ссылки выполняется позднее в worker. */
public final class FormHandler implements HttpHandler {
    @Override
    public void handle(HttpExchange exchange) throws IOException {
        if (HttpResponses.allow(exchange, "GET")) {
            HttpResponses.html(exchange, 200, Pages.form("", "", ""));
        }
    }
}
