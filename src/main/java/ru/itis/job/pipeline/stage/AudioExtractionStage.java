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

/** Извлекает одну часть моноаудио и сохраняет её в бакете. */
public final class AudioExtractionStage implements StageHandler {
    private final JobFiles files;
    private final MediaExtractor media;

    public AudioExtractionStage(JobFiles files, MediaExtractor media) {
        this.files = files;
        this.media = media;
    }

    @Override
    public Stage stage() { return Stage.EXTRACT; }

    @Override
    public Transition handle(StageContext context) throws IOException, JobFailure {
        Progress progress = context.progress();
        String attempt = context.attemptPrefix();
        double start = progress.parts.size() * (double) ProcessingPolicy.AUDIO_PART_SECONDS;
        String key = attempt + "audio.ogg";
        media.extract(files.signedGet(progress.videoKey, ProcessingPolicy.VIDEO_LINK_LIFETIME, false), start,
                Math.min(ProcessingPolicy.AUDIO_PART_SECONDS, progress.duration - start),
                audio -> files.putAudio(key, audio, System.nanoTime() + ProcessingPolicy.STAGE_TIMEOUT.toNanos()));
        progress.parts.add(new Progress.AudioPart(key, "", ""));
        return context.processing(Stage.TRANSCRIBE, context.now());
    }
}
