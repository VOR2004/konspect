package ru.itis.job.service;

import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import ru.itis.job.model.Job;
import ru.itis.job.model.JobStatus;
import ru.itis.job.port.JobRepository;
import ru.itis.support.Messages;

/** Создаёт задачи и возвращает актуальную историю для веб-интерфейса. */
public final class JobService {
    private final JobRepository repository;
    private final Clock clock;
    private final Runnable dispatch;

    public JobService(JobRepository repository, Clock clock, Runnable dispatch) {
        this.repository = repository;
        this.clock = clock;
        this.dispatch = dispatch;
    }

    public Job create(String title, String videoUrl) {
        if (title.isBlank() || videoUrl.isBlank()) {
            throw new IllegalArgumentException(Messages.get("job.fields.required"));
        }
        Job job = new Job(UUID.randomUUID(), clock.instant().truncatedTo(ChronoUnit.MILLIS), title, videoUrl, JobStatus.QUEUED);
        repository.save(job);
        dispatch.run();
        return job;
    }

    public java.util.Optional<Job> findById(UUID id) {
        repository.expire(clock.instant());
        return repository.findById(id);
    }

    public List<Job> findAllNewestFirst() {
        repository.expire(clock.instant());
        return repository.findAllNewestFirst();
    }
}
