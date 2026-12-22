package ru.itis.job.port;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import ru.itis.job.model.Job;
import ru.itis.job.model.JobEvent;
import ru.itis.job.model.Transition;
import ru.itis.job.model.WorkClaim;

/** Хранит задачи, прогресс и исходящие события; атомарно захватывает и завершает этапы. */
public interface JobRepository extends AutoCloseable {
    void save(Job job);
    List<Job> findAllNewestFirst();
    Optional<Job> findById(UUID id);
    List<JobEvent> findPendingEvents(int limit, Instant now);
    default List<JobEvent> findPendingEvents(int limit) { return findPendingEvents(limit, Instant.now()); }
    void markPublished(UUID eventId);
    WorkClaim claim(JobEvent event, UUID token, Instant now, Instant leaseUntil);
    void advance(WorkClaim claim, Transition result, Instant now);
    void expire(Instant now);
    void recoverDue(Instant now, int limit);
    @Override default void close() { }
}
