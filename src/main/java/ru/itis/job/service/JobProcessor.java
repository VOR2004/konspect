package ru.itis.job.service;

import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

import ru.itis.job.exception.InvalidVideoException;
import ru.itis.job.exception.JobFailure;
import ru.itis.job.model.JobEvent;
import ru.itis.job.model.JobStatus;
import ru.itis.job.model.Stage;
import ru.itis.job.model.Transition;
import ru.itis.job.model.WorkClaim;
import ru.itis.job.pipeline.LecturePipeline;
import ru.itis.job.pipeline.ProcessingPolicy;
import ru.itis.job.port.JobRepository;
import ru.itis.support.Messages;

/** Захватывает этап, вызывает конвейер и сохраняет переход либо повторную попытку. */
public final class JobProcessor {
    private final JobRepository repository;
    private final LecturePipeline stages;
    private final Clock clock;
    private final OutboxDispatcher dispatcher;

    public JobProcessor(JobRepository repository, LecturePipeline stages, Clock clock, OutboxDispatcher dispatcher) {
        this.repository = repository;
        this.stages = stages;
        this.clock = clock;
        this.dispatcher = dispatcher;
    }

    public void process(JobEvent event) {
        Instant now = clock.instant();
        repository.expire(now);
        WorkClaim claim = repository.claim(event, UUID.randomUUID(), now, now.plus(ProcessingPolicy.LEASE));
        if (claim.state() == WorkClaim.State.OBSOLETE) { return; }
        if (claim.state() == WorkClaim.State.BUSY) { throw new IllegalStateException(Messages.get("job.stage.busy")); }
        Transition result = performAttempt(claim, now);
        // Не перехватываем сбой сохранения: неизвестный результат транзакции требует повторной доставки.
        repository.advance(claim, result, clock.instant());
        dispatcher.run();
    }

    private Transition performAttempt(WorkClaim claim, Instant now) {
        Stage stage = claim.event().stage();
        try {
            if (claim.attempt() > ProcessingPolicy.MAX_ATTEMPTS && stage != Stage.CLEANUP) {
                throw JobFailure.attemptsExhausted(stage);
            }
            return stages.perform(claim, now);
        } catch (InvalidVideoException | JobFailure exception) {
            return failure(claim, now, exception.getMessage());
        } catch (IOException | RuntimeException exception) {
            System.err.println("Ошибка этапа " + stage + " задачи " + claim.job().id()
                    + ": " + exception.getClass().getSimpleName());
            if (claim.attempt() >= ProcessingPolicy.MAX_ATTEMPTS && stage != Stage.CLEANUP) {
                return failure(claim, now, JobFailure.stageFailed(stage).getMessage());
            }
            return retry(claim, now);
        }
    }

    private static Transition retry(WorkClaim claim, Instant now) {
        long delay = claim.event().stage() == Stage.CLEANUP
                ? ProcessingPolicy.CLEANUP_RETRY_DELAY.toSeconds()
                : Math.min(60, ProcessingPolicy.RETRY_DELAY.toSeconds() * claim.attempt());
        return new Transition(claim.event().stage(), claim.progress(), claim.job().status(), claim.job().error(),
                claim.job().videoKey(), claim.job().pdfKey(), now.plusSeconds(delay), claim.attempt(), 0);
    }

    private static Transition failure(WorkClaim claim, Instant now, String message) {
        return new Transition(Stage.CLEANUP, claim.progress(), JobStatus.FAILED, message,
                claim.job().videoKey(), "", now.plus(ProcessingPolicy.CLEANUP_DELAY), 0, now.toEpochMilli());
    }

    public int maintain() {
        Instant now = clock.instant();
        repository.expire(now);
        repository.recoverDue(now, 500);
        return dispatcher.dispatchPending();
    }
}
