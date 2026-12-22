package ru.itis.job.pipeline.stage;

import java.io.IOException;
import java.time.Instant;

import ru.itis.job.exception.JobFailure;
import ru.itis.job.model.Progress;
import ru.itis.job.model.Stage;
import ru.itis.job.model.Transition;
import ru.itis.job.pipeline.ProcessingPolicy;
import ru.itis.job.pipeline.StageContext;
import ru.itis.job.pipeline.StageHandler;
import ru.itis.job.port.JobFiles;
import ru.itis.job.port.SpeechRecognition;

/** Сохраняет готовую расшифровку либо планирует повторную проверку. */
public final class TranscriptionPollStage implements StageHandler {
    private final JobFiles files;
    private final SpeechRecognition speech;

    public TranscriptionPollStage(JobFiles files, SpeechRecognition speech) {
        this.files = files;
        this.speech = speech;
    }

    @Override
    public Stage stage() { return Stage.POLL; }

    @Override
    public Transition handle(StageContext context) throws IOException, JobFailure {
        Progress progress = context.progress();
        Instant now = context.now();
        String attempt = context.attemptPrefix();
        Stage next = Stage.SUMMARIZE;
        Instant due = context.now();
        for (int index = 0; index < progress.parts.size(); index++) {
            var part = progress.parts.get(index);
            if (!part.transcript().isEmpty()) { continue; }
            var result = speech.result(part.operation());
            if (result.isEmpty()) {
                next = Stage.POLL;
                due = now.plus(ProcessingPolicy.RECOGNITION_POLL_DELAY);
            } else {
                String key = attempt + "transcript.txt";
                files.putText(key, result.get());
                progress.parts.set(index, new Progress.AudioPart(part.key(), part.operation(), key));
                next = index + 1 < progress.parts.size() ? Stage.POLL : Stage.SUMMARIZE;
            }
            break;
        }
        return context.processing(next, due);
    }
}
