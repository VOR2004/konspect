package ru.itis.web.server;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.time.ZoneId;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Function;

import ru.itis.job.model.Job;
import ru.itis.job.service.JobService;
import ru.itis.web.handler.FormHandler;
import ru.itis.web.handler.JobsHandler;
import ru.itis.web.handler.PdfDownloadHandler;
import ru.itis.web.handler.StylesHandler;
import ru.itis.web.handler.WebRouter;

import com.sun.net.httpserver.HttpServer;

/** Запускает публичный HTTP-сервер с формой, списком задач и скачиванием PDF. */
public final class WebServer implements ApplicationServer {
    private final HttpServer server;
    private final ExecutorService executor;

    private WebServer(InetSocketAddress address, JobService jobs, ZoneId zone, Function<Job, URI> pdfLinks) throws IOException {
        var router = new WebRouter(Map.of(
                "/", new FormHandler(),
                "/jobs", new JobsHandler(jobs, zone),
                "/styles.css", new StylesHandler()), new PdfDownloadHandler(jobs, pdfLinks));
        server = HttpServer.create(address, 0);
        executor = Executors.newFixedThreadPool(16);
        server.setExecutor(executor);
        server.createContext("/", router);
    }

    public static WebServer start(InetSocketAddress address, JobService jobs, ZoneId zone, Function<Job, URI> pdfLinks) throws IOException {
        WebServer application = new WebServer(address, jobs, zone, pdfLinks);
        application.server.start();
        return application;
    }

    public int port() {
        return server.getAddress().getPort();
    }

    @Override
    public void close() {
        server.stop(0);
        executor.shutdownNow();
    }
}
