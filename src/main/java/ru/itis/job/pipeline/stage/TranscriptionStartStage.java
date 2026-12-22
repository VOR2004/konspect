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
import ru.itis.job.port.SpeechRecognition;

/** Запускает SpeechKit для извлечённой части аудио. */
public final class TranscriptionStartStage implements StageHandler {
    private final JobFiles files;
    private final SpeechRecognition speech;

    public TranscriptionStartStage(JobFiles files, SpeechRecognition speech) {
        this.files = files;
        this.speech = speech;
    }

    @Override
    public Stage stage() { return Stage.TRANSCRIBE; }

    @Override
    public Transition handle(StageContext context) throws IOException, JobFailure {
        Progress progress = context.progress();
        int index = progress.parts.size() - 1;
        var part = progress.parts.get(index);
        String operation = speech.start(files.signedGet(part.key(), ProcessingPolicy.AUDIO_LINK_LIFETIME, false));
        progress.parts.set(index, new Progress.AudioPart(part.key(), operation, ""));
        return context.processing(progress.parts.size() * (double) ProcessingPolicy.AUDIO_PART_SECONDS < progress.duration ? Stage.EXTRACT : Stage.POLL, context.now());
    }
}
