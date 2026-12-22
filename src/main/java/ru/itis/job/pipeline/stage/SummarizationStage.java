package ru.itis.job.pipeline.stage;

import java.io.IOException;

import ru.itis.job.exception.JobFailure;
import ru.itis.job.model.Progress;
import ru.itis.job.model.Stage;
import ru.itis.job.model.Transition;
import ru.itis.job.pipeline.ProcessingPolicy;
import ru.itis.job.pipeline.StageContext;
import ru.itis.job.pipeline.StageHandler;
import ru.itis.job.pipeline.TextChunks;
import ru.itis.job.port.JobFiles;
import ru.itis.job.port.SummaryGenerator;

/** Создаёт краткий конспект одного фрагмента расшифровки. */
public final class SummarizationStage implements StageHandler {
    private final JobFiles files;
    private final SummaryGenerator summaries;

    public SummarizationStage(JobFiles files, SummaryGenerator summaries) {
        this.files = files;
        this.summaries = summaries;
    }

    @Override
    public Stage stage() { return Stage.SUMMARIZE; }

    @Override
    public Transition handle(StageContext context) throws IOException, JobFailure {
        Progress progress = context.progress();
        String attempt = context.attemptPrefix();
        Stage next;
        while (progress.textPart < progress.parts.size()) {
            var part = progress.parts.get(progress.textPart);
            var chunks = TextChunks.split(files.readText(part.transcript()), ProcessingPolicy.TEXT_CHUNK_CHARACTERS);
            if (chunks.isEmpty()) { progress.textPart++; progress.textChunk = 0; continue; }
            String summary = summaries.generate(chunks.get(progress.textChunk), false);
            String key = attempt + "summary.txt";
            files.putText(key, summary);
            progress.summaries.add(key);
            progress.textChunk++;
            if (progress.textChunk >= chunks.size()) { progress.textChunk = 0; progress.textPart++; }
            break;
        }
        if (progress.textPart >= progress.parts.size() && progress.summaries.isEmpty()) {
            throw JobFailure.noSpeech();
        }
        next = progress.textPart < progress.parts.size() ? Stage.SUMMARIZE
                : progress.summaries.size() == 1 ? Stage.PDF : Stage.MERGE;
        return context.processing(next, context.now());
    }
}
