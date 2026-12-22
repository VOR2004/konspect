package ru.itis.web.handler;

import java.io.IOException;
import java.net.URI;
import java.util.UUID;
import java.util.function.Function;

import ru.itis.job.model.Job;
import ru.itis.job.model.JobObjectKeys;
import ru.itis.job.model.JobStatus;
import ru.itis.job.service.JobService;
import ru.itis.web.http.HttpRequestException;
import ru.itis.web.http.HttpResponses;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

/** Проверяет готовность PDF и выдаёт временную подписанную ссылку строго на файл этой задачи. */
public final class PdfDownloadHandler implements HttpHandler {
    private final JobService jobs;
    private final Function<Job, URI> pdfLinks;

    public PdfDownloadHandler(JobService jobs, Function<Job, URI> pdfLinks) {
        this.jobs = jobs;
        this.pdfLinks = pdfLinks;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        if (!HttpResponses.allow(exchange, "GET")) { return; }
        UUID id;
        try { id = UUID.fromString(exchange.getRequestURI().getPath().split("/")[2]); }
        catch (IllegalArgumentException exception) { throw HttpRequestException.jobNotFound(); }
        Job job = jobs.findById(id).orElseThrow(HttpRequestException::jobNotFound);
        if (job.status() != JobStatus.SUCCEEDED || !job.pdfKey().equals(JobObjectKeys.pdf(id))) {
            throw HttpRequestException.pdfNotReady();
        }
        HttpResponses.redirect(exchange, pdfLinks.apply(job).toString());
    }
}
