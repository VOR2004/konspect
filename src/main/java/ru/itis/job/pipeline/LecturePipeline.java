package ru.itis.job.pipeline;

import java.io.IOException;
import java.time.Instant;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import ru.itis.job.exception.InvalidVideoException;
import ru.itis.job.exception.JobFailure;
import ru.itis.job.model.Stage;
import ru.itis.job.model.Transition;
import ru.itis.job.model.WorkClaim;
import ru.itis.job.pipeline.stage.AudioExtractionStage;
import ru.itis.job.pipeline.stage.CleanupStage;
import ru.itis.job.pipeline.stage.MediaProbeStage;
import ru.itis.job.pipeline.stage.PdfCreationStage;
import ru.itis.job.pipeline.stage.SummarizationStage;
import ru.itis.job.pipeline.stage.SummaryMergeStage;
import ru.itis.job.pipeline.stage.TranscriptionPollStage;
import ru.itis.job.pipeline.stage.TranscriptionStartStage;
import ru.itis.job.pipeline.stage.VideoDownloadStage;
import ru.itis.job.port.JobFiles;
import ru.itis.job.port.MediaExtractor;
import ru.itis.job.port.PdfRenderer;
import ru.itis.job.port.SpeechRecognition;
import ru.itis.job.port.SummaryGenerator;
import ru.itis.job.port.VideoLoader;
import ru.itis.support.Messages;

/** Маршрутизирует сохранённый этап в его обработчик; сами действия находятся в pipeline.stage. */
public final class LecturePipeline {
    private final Map<Stage, StageHandler> handlers = new EnumMap<>(Stage.class);

    public LecturePipeline(VideoLoader video, JobFiles files, MediaExtractor media,
                         SpeechRecognition speech, SummaryGenerator summaries, PdfRenderer pdf) {
        List<StageHandler> stages = List.of(
                new VideoDownloadStage(video),
                new MediaProbeStage(files, media),
                new AudioExtractionStage(files, media),
                new TranscriptionStartStage(files, speech),
                new TranscriptionPollStage(files, speech),
                new SummarizationStage(files, summaries),
                new SummaryMergeStage(files, summaries),
                new PdfCreationStage(files, pdf),
                new CleanupStage(files, speech));
        for (StageHandler handler : stages) {
            handlers.put(handler.stage(), handler);
        }
    }

    public Transition perform(WorkClaim claim, Instant now) throws IOException, JobFailure, InvalidVideoException {
        StageHandler handler = handlers.get(claim.event().stage());
        if (handler == null) { throw new IllegalStateException(Messages.get("job.stage.done")); }
        return handler.handle(new StageContext(claim, now));
    }
}
