package ru.itis.web.handler;

import java.io.IOException;
import java.util.function.Consumer;
import java.util.function.IntSupplier;

import ru.itis.job.model.JobEvent;
import ru.itis.web.http.HttpResponses;
import ru.itis.web.http.QueueEventParser;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

/** Принимает приватные вызовы таймера и очереди, подтверждая только сохранённую обработку. */
public final class WorkerHandler implements HttpHandler {
    private static final int MAX_REQUEST_BYTES = 16 * 1024;
    private final IntSupplier maintenance;
    private final Consumer<JobEvent> processJob;

    public WorkerHandler(IntSupplier maintenance, Consumer<JobEvent> processJob) {
        this.maintenance = maintenance;
        this.processJob = processJob;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        try {
            String path = exchange.getRequestURI().getPath();
            if (!path.equals("/") && !path.equals("/queue")) {
                HttpResponses.jsonError(exchange, 404, "worker.route.missing");
                return;
            }
            if (!exchange.getRequestMethod().equals("POST")) {
                exchange.getResponseHeaders().set("Allow", "POST");
                HttpResponses.jsonError(exchange, 405, "worker.method");
                return;
            }
            byte[] body = exchange.getRequestBody().readNBytes(MAX_REQUEST_BYTES + 1);
            if (body.length > MAX_REQUEST_BYTES) {
                HttpResponses.jsonError(exchange, 413, "worker.request.large");
                return;
            }
            if (path.equals("/queue")) {
                JobEvent event;
                try {
                    event = QueueEventParser.parse(body);
                } catch (RuntimeException exception) {
                    HttpResponses.jsonError(exchange, 400, "worker.event.invalid");
                    return;
                }
                processJob.accept(event);
                HttpResponses.json(exchange, 200, "{\"processed\":1}");
            } else {
                int published = maintenance.getAsInt();
                HttpResponses.json(exchange, 200, "{\"published\":" + published + "}");
            }
        } catch (RuntimeException exception) {
            System.err.println("Ошибка worker: " + exception.getClass().getSimpleName());
            HttpResponses.jsonError(exchange, 500, "worker.failed");
        } finally {
            exchange.close();
        }
    }

}
