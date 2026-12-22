package ru.itis.job.pipeline;

import java.time.Instant;

import ru.itis.job.model.Job;
import ru.itis.job.model.JobObjectKeys;
import ru.itis.job.model.JobStatus;
import ru.itis.job.model.Progress;
import ru.itis.job.model.Stage;
import ru.itis.job.model.Transition;
import ru.itis.job.model.WorkClaim;

/** Изолированная копия прогресса попытки: неудачный этап не меняет сохранённое состояние. */
public record StageContext(WorkClaim claim, Progress progress, Instant now) {
    public StageContext(WorkClaim claim, Instant now) {
        this(claim, claim.progress().copy(), now);
    }

    public Job job() { return claim.job(); }

    public String attemptPrefix() {
        return JobObjectKeys.attemptPrefix(job().id(), claim.token());
    }

    public Transition processing(Stage next, Instant due) {
        return new Transition(next, progress, JobStatus.PROCESSING, "", progress.videoKey, "", due, 0, 0);
    }
}
