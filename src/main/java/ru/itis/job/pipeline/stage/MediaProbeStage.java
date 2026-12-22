package ru.itis.job.pipeline.stage;

import java.io.IOException;

import ru.itis.job.exception.JobFailure;
import ru.itis.job.model.Progress;
import ru.itis.job.model.Stage;
import ru.itis.job.model.Transition;
import ru.itis.job.pipeline.ProcessingPolicy;
import ru.itis.job.pipeline.StageContext;
import ru.itis.job.pipeline.StageHandler;
import ru.itis.job.port.JobFiles;
import ru.itis.job.port.MediaExtractor;

/** Проверяет дорожки MP4 и определяет длительность аудио. */
public final class MediaProbeStage implements StageHandler {
    private final JobFiles files;
    private final MediaExtractor media;

    public MediaProbeStage(JobFiles files, MediaExtractor media) {
        this.files = files;
        this.media = media;
    }

    @Override
    public Stage stage() { return Stage.PROBE; }

    @Override
    public Transition handle(StageContext context) throws IOException, JobFailure {
        Progress progress = context.progress();
        progress.duration = media.probe(files.signedGet(progress.videoKey, ProcessingPolicy.VIDEO_LINK_LIFETIME, false));
        if (!Double.isFinite(progress.duration) || progress.duration <= 0) {
            throw JobFailure.unknownDuration();
        }
        return context.processing(Stage.EXTRACT, context.now());
    }
}
