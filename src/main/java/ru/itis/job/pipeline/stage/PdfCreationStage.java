package ru.itis.job.pipeline.stage;

import java.io.IOException;
import java.time.Instant;

import ru.itis.job.model.Job;
import ru.itis.job.model.JobObjectKeys;
import ru.itis.job.model.JobStatus;
import ru.itis.job.model.Progress;
import ru.itis.job.model.Stage;
import ru.itis.job.model.Transition;
import ru.itis.job.pipeline.ProcessingPolicy;
import ru.itis.job.pipeline.StageContext;
import ru.itis.job.pipeline.StageHandler;
import ru.itis.job.port.JobFiles;
import ru.itis.job.port.PdfRenderer;

/** Сохраняет PDF с названием лекции и отмечает успешное завершение. */
public final class PdfCreationStage implements StageHandler {
    private final JobFiles files;
    private final PdfRenderer pdf;

    public PdfCreationStage(JobFiles files, PdfRenderer pdf) {
        this.files = files;
        this.pdf = pdf;
    }

    @Override
    public Stage stage() { return Stage.PDF; }

    @Override
    public Transition handle(StageContext context) throws IOException {
        Job job = context.job();
        Progress progress = context.progress();
        Instant now = context.now();
        String key = JobObjectKeys.pdf(job.id());
        files.putPdf(key, pdf.render(job.title(), files.readText(progress.summaries.getFirst())));
        return new Transition(Stage.CLEANUP, progress, JobStatus.SUCCEEDED, "", progress.videoKey,
                key, now.plus(ProcessingPolicy.CLEANUP_DELAY), 0, now.toEpochMilli());
    }
}
