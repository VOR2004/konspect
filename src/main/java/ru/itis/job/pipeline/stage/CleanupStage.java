package ru.itis.job.pipeline.stage;

import java.io.IOException;
import java.time.Instant;

import ru.itis.job.model.Job;
import ru.itis.job.model.JobStatus;
import ru.itis.job.model.Progress;
import ru.itis.job.model.Stage;
import ru.itis.job.model.Transition;
import ru.itis.job.pipeline.ProcessingPolicy;
import ru.itis.job.pipeline.StageContext;
import ru.itis.job.pipeline.StageHandler;
import ru.itis.job.port.JobFiles;
import ru.itis.job.port.SpeechRecognition;
import ru.itis.support.Messages;

/** Удаляет временные файлы и результаты SpeechKit, сохраняя готовый PDF. */
public final class CleanupStage implements StageHandler {
    private final JobFiles files;
    private final SpeechRecognition speech;

    public CleanupStage(JobFiles files, SpeechRecognition speech) {
        this.files = files;
        this.speech = speech;
    }

    @Override
    public Stage stage() { return Stage.CLEANUP; }

    @Override
    public Transition handle(StageContext context) throws IOException {
        Job job = context.job();
        Progress progress = context.progress();
        Instant now = context.now();
        long deadline = System.nanoTime() + ProcessingPolicy.STAGE_TIMEOUT.toNanos();
        files.cleanup(job.id(), job.status() != JobStatus.SUCCEEDED);
        for (var part : progress.parts) {
            if (System.nanoTime() > deadline) { throw new IOException(Messages.get("storage.cleanup.deferred")); }
            if (!part.operation().isEmpty()) { speech.delete(part.operation()); }
        }
        return new Transition(Stage.DONE, new Progress(), job.status(), job.error(),
                "", job.pdfKey(), now, 0, 0);
    }
}
