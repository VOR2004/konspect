package ru.itis.web.handler;

import java.io.IOException;
import java.time.ZoneId;

import ru.itis.job.service.JobService;
import ru.itis.support.Messages;
import ru.itis.web.http.FormData;
import ru.itis.web.http.HttpResponses;
import ru.itis.web.view.Pages;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

/** Создаёт задачу из формы и показывает общий список задач, начиная с новых. */
public final class JobsHandler implements HttpHandler {
    private final JobService jobs;
    private final ZoneId zone;

    public JobsHandler(JobService jobs, ZoneId zone) { this.jobs = jobs; this.zone = zone; }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        switch (exchange.getRequestMethod()) {
            case "GET" -> HttpResponses.html(exchange, 200, Pages.jobs(jobs.findAllNewestFirst(), zone));
            case "POST" -> create(exchange);
            default -> HttpResponses.allow(exchange, "GET, POST");
        }
    }

    private void create(HttpExchange exchange) throws IOException {
        FormData form = FormData.read(exchange);
        if (form.incomplete()) {
            HttpResponses.html(exchange, 422, Pages.form(form.title(), form.videoUrl(), Messages.get("web.form.required")));
            return;
        }
        jobs.create(form.title(), form.videoUrl());
        HttpResponses.redirect(exchange, "/jobs");
    }
}
