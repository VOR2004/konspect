package ru.itis.job.pipeline.stage;

import java.io.IOException;
import java.util.ArrayList;

import ru.itis.job.exception.JobFailure;
import ru.itis.job.model.Progress;
import ru.itis.job.model.Stage;
import ru.itis.job.model.Transition;
import ru.itis.job.pipeline.StageContext;
import ru.itis.job.pipeline.StageHandler;
import ru.itis.job.port.JobFiles;
import ru.itis.job.port.SummaryGenerator;

/** Попарно объединяет конспекты до получения одного итогового текста. */
public final class SummaryMergeStage implements StageHandler {
    private final JobFiles files;
    private final SummaryGenerator summaries;

    public SummaryMergeStage(JobFiles files, SummaryGenerator summaries) {
        this.files = files;
        this.summaries = summaries;
    }

    @Override
    public Stage stage() { return Stage.MERGE; }

    @Override
    public Transition handle(StageContext context) throws IOException, JobFailure {
        Progress progress = context.progress();
        String attempt = context.attemptPrefix();
        Stage next;
        String first = progress.summaries.get(progress.mergeCursor++);
        String key = first;
        if (progress.mergeCursor < progress.summaries.size()) {
            String second = progress.summaries.get(progress.mergeCursor++);
            String summary = summaries.generate(files.readText(first) + "\n\n" + files.readText(second), true);
            key = attempt + "merged-summary.txt";
            files.putText(key, summary);
        }
        progress.merged.add(key);
        next = Stage.MERGE;
        if (progress.mergeCursor >= progress.summaries.size()) {
            progress.summaries = new ArrayList<>(progress.merged);
            progress.merged.clear();
            progress.mergeCursor = 0;
            if (progress.summaries.size() == 1) { next = Stage.PDF; }
        }
        return context.processing(next, context.now());
    }
}
