package ru.itis.web.server;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.function.IntSupplier;

import ru.itis.job.model.JobEvent;
import ru.itis.job.service.OutboxDispatcher;
import ru.itis.web.handler.WorkerHandler;

import com.sun.net.httpserver.HttpServer;

/** Запускает приватный HTTP-сервер worker с двумя параллельными обработчиками. */
public final class MaintenanceServer implements ApplicationServer {
    private final HttpServer server;
    private final ExecutorService executor;

    private MaintenanceServer(InetSocketAddress address, IntSupplier maintenance, Consumer<JobEvent> processJob) throws IOException {
        server = HttpServer.create(address, 0);
        executor = Executors.newFixedThreadPool(2);
        server.setExecutor(executor);
        server.createContext("/", new WorkerHandler(maintenance, processJob));
    }

    public static MaintenanceServer start(InetSocketAddress address, IntSupplier maintenance,
                                          Consumer<JobEvent> processJob) throws IOException {
        MaintenanceServer application = new MaintenanceServer(address, maintenance, processJob);
        application.server.start();
        return application;
    }

    public static MaintenanceServer start(InetSocketAddress address, OutboxDispatcher dispatcher,
                                          Consumer<JobEvent> processJob) throws IOException {
        return start(address, dispatcher::dispatchPending, processJob);
    }

    @Override
    public int port() {
        return server.getAddress().getPort();
    }

    @Override
    public void close() {
        server.stop(0);
        executor.shutdownNow();
    }
}
