package ru.itis.application;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;

import ru.itis.config.AppConfig;
import ru.itis.config.ApplicationSettings;
import ru.itis.infrastructure.ai.YandexSummaryGenerator;
import ru.itis.infrastructure.disk.YandexDiskVideoLoader;
import ru.itis.infrastructure.http.CloudHttp;
import ru.itis.infrastructure.media.FfmpegMediaExtractor;
import ru.itis.infrastructure.pdf.PdfBoxRenderer;
import ru.itis.infrastructure.queue.YmqJobPublisher;
import ru.itis.infrastructure.speech.YandexSpeechRecognition;
import ru.itis.infrastructure.storage.ObjectStorageJobFiles;
import ru.itis.infrastructure.ydb.YdbJobRepository;
import ru.itis.job.pipeline.LecturePipeline;
import ru.itis.job.pipeline.ProcessingPolicy;
import ru.itis.job.port.JobPublisher;
import ru.itis.job.port.JobRepository;
import ru.itis.job.service.JobProcessor;
import ru.itis.job.service.JobService;
import ru.itis.job.service.OutboxDispatcher;
import ru.itis.web.server.ApplicationServer;
import ru.itis.web.server.MaintenanceServer;
import ru.itis.web.server.WebServer;

/** Собирает зависимости приложения и связывает HTTP, обработку задач и облачные адаптеры. */
public final class ApplicationBootstrap {
    private final AppConfig config;
    private final ApplicationSettings settings;
    private final Clock clock = Clock.systemUTC();
    private final List<AutoCloseable> resources = new ArrayList<>();

    public ApplicationBootstrap(AppConfig config) {
        this.config = config;
        this.settings = ApplicationSettings.from(config);
    }

    public void start() throws IOException {
        try {
            JobRepository repository = register(YdbJobRepository.fromConfig(config));
            JobPublisher publisher = register(new YmqJobPublisher(config.require("QUEUE_URL"), accessKey(), secretKey()));
            ObjectStorageJobFiles files = register(new ObjectStorageJobFiles(config.require("STORAGE_BUCKET"), accessKey(), secretKey()));
            var dispatcher = new OutboxDispatcher(repository, publisher, clock);
            ApplicationServer server = settings.worker()
                    ? worker(repository, files, dispatcher) : web(repository, files, dispatcher);
            register(server);
            Runtime.getRuntime().addShutdownHook(new Thread(this::closeResources));
            System.out.println("Приложение доступно: http://localhost:" + server.port());
        } catch (IOException | RuntimeException exception) {
            closeResources();
            throw exception;
        }
    }

    private ApplicationServer web(JobRepository repository, ObjectStorageJobFiles files, OutboxDispatcher dispatcher) throws IOException {
        var jobs = new JobService(repository, clock, dispatcher);
        var address = new InetSocketAddress(settings.port());
        return WebServer.start(address, jobs, settings.zone(),
                job -> files.signedGet(job.pdfKey(), ProcessingPolicy.PDF_LINK_LIFETIME, true));
    }

    private ApplicationServer worker(JobRepository repository, ObjectStorageJobFiles files, OutboxDispatcher dispatcher) throws IOException {
        var http = register(new CloudHttp(config));
        String model = config.get("SUMMARY_MODEL_URI", "gpt://" + config.require("FOLDER_ID") + "/yandexgpt-5.1");
        var stages = new LecturePipeline(new YandexDiskVideoLoader(files), files, new FfmpegMediaExtractor(),
                new YandexSpeechRecognition(http), new YandexSummaryGenerator(http, model),
                new PdfBoxRenderer(config.get("PDF_FONT", "")));
        var processor = new JobProcessor(repository, stages, clock, dispatcher);
        return MaintenanceServer.start(new InetSocketAddress(settings.port()), processor::maintain, processor::process);
    }

    private String accessKey() { return config.require("AWS_ACCESS_KEY_ID"); }
    private String secretKey() { return config.require("AWS_SECRET_ACCESS_KEY"); }

    private <T extends AutoCloseable> T register(T resource) {
        resources.add(resource);
        return resource;
    }

    private void closeResources() {
        for (var resource : resources.reversed()) {
            try { resource.close(); }
            catch (Exception exception) {
                System.err.println("Не удалось закрыть ресурс: " + exception.getClass().getSimpleName());
            }
        }
    }
}
