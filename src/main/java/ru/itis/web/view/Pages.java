package ru.itis.web.view;

import java.io.IOException;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

import ru.itis.job.model.Job;
import ru.itis.job.model.JobStatus;
import ru.itis.support.Messages;

import freemarker.template.Configuration;
import freemarker.template.TemplateException;
import freemarker.template.TemplateExceptionHandler;

/** Строит модели страниц и отображает отдельные FreeMarker-шаблоны с экранированием текста. */
public final class Pages {
    private static final Configuration TEMPLATES = configureTemplates();

    private Pages() {
    }

    public static String form(String title, String videoUrl, String error) {
        return render("form.ftlh", Map.of("lectureTitle", title, "videoUrl", videoUrl, "error", error));
    }

    public static String jobs(List<Job> jobs, ZoneId zone) {
        DateTimeFormatter time = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm XXX").withZone(zone);
        var rows = jobs.stream().map(job -> Map.of(
                "id", job.id().toString(),
                "createdAt", job.createdAt().toString(),
                "createdAtLabel", time.format(job.createdAt()),
                "title", job.title(),
                "videoUrl", job.videoUrl(),
                "status", job.status().label(),
                "error", job.error(),
                "processing", job.status() == JobStatus.PROCESSING,
                "phase", job.stage().label(),
                "pdfReady", job.status() == JobStatus.SUCCEEDED && !job.pdfKey().isEmpty()
        )).toList();
        return render("jobs.ftlh", Map.of("jobs", rows));
    }

    public static String error(String message) {
        return render("error.ftlh", Map.of("message", message));
    }

    private static Configuration configureTemplates() {
        Configuration configuration = new Configuration(Configuration.VERSION_2_3_35);
        configuration.setClassForTemplateLoading(Pages.class, "/templates");
        configuration.setDefaultEncoding(StandardCharsets.UTF_8.name());
        configuration.setRecognizeStandardFileExtensions(true);
        configuration.setTemplateExceptionHandler(TemplateExceptionHandler.RETHROW_HANDLER);
        configuration.setLogTemplateExceptions(false);
        return configuration;
    }

    private static String render(String templateName, Map<String, ?> model) {
        try {
            StringWriter output = new StringWriter();
            TEMPLATES.getTemplate(templateName).process(model, output);
            return output.toString();
        } catch (IOException | TemplateException exception) {
            throw new IllegalStateException(Messages.get("web.render.failed"), exception);
        }
    }
}
